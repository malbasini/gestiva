package com.gestiva.accounting.v2.period;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Service
public class AccountingFiscalYearService {
    public enum State { NOT_CONFIGURED, OPEN, CLOSED }

    public record FiscalYear(int year, State state) {
        public LocalDate from() { return LocalDate.of(year, 1, 1); }
        public LocalDate to() { return LocalDate.of(year, 12, 31); }
        public boolean permitsPosting() { return state != State.CLOSED; }

        public String label() {
            return switch (state) {
                case NOT_CONFIGURED -> "Non configurato";
                case OPEN -> "Aperto";
                case CLOSED -> "Chiuso";
            };
        }
        public boolean configured() { return state != State.NOT_CONFIGURED; }

    }


    public record FiscalEvent(String operation, long version, String actor,
                              String reason, LocalDateTime at) {
        public String label() {
            return switch (operation) {
                case "CREATED" -> "Creazione";
                case "CLOSED" -> "Chiusura";
                case "REOPENED" -> "Riapertura";
                default -> throw new BusinessException("Evento esercizio non valido.");
            };
        }
    }

    public record Overview(long tenantId, long companyId, FiscalYear selected,
                           List<FiscalYear> configured, List<FiscalEvent> events) {
        // The latest audit event supplies the expected version to the form.
        // The write path checks it against the locked, authoritative year row.
        public long selectedVersion() {
            return selected.configured() && !events.isEmpty() ? events.getFirst().version() : -1L;
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Overview overview(int year) {
        Long tenant = tenantContext.getCurrentTenantId();
        Long company = companyContext.requireCurrentCompanyId();
        if (tenant == null || tenant <= 0 || company == null || company <= 0) {
            throw new BusinessException("Società contabile non disponibile.");
        }
        if (year < 1000 || year > 9999) {
            throw new BusinessException("Indica un anno da 1000 a 9999.");
        }
        var configured = jdbc.query("""
                SELECT fiscal_year, state FROM accounting_fiscal_year
                WHERE tenant_id=? AND company_id=?
                ORDER BY fiscal_year DESC
                """, (rs, row) -> new FiscalYear(rs.getInt("fiscal_year"),
                        persistedState(rs.getString("state"))), tenant, company);
        FiscalYear selected = configured.stream().filter(f -> f.year() == year)
                .findFirst().orElse(new FiscalYear(year, State.NOT_CONFIGURED));
        var events = jdbc.query("""
                SELECT event_type, state_version, actor_name, reason, created_at
                FROM accounting_fiscal_year_event
                WHERE tenant_id=? AND company_id=? AND fiscal_year=?
                ORDER BY state_version DESC LIMIT 100
                """, (rs, row) -> new FiscalEvent(rs.getString("event_type"),
                        rs.getLong("state_version"), rs.getString("actor_name"),
                        rs.getString("reason"), rs.getObject("created_at", LocalDateTime.class)),
                tenant, company, year);
        return new Overview(tenant, company, selected, List.copyOf(configured), List.copyOf(events));
    }

    private static State persistedState(String value) {
        if ("OPEN".equals(value)) return State.OPEN;
        if ("CLOSED".equals(value)) return State.CLOSED;
        throw new BusinessException("Stato dell'esercizio contabile non valido.");
    }

    private static final String SELECT = """
            SELECT state FROM accounting_fiscal_year
            WHERE tenant_id=? AND company_id=? AND fiscal_year=?
            """;

    private final JdbcTemplate jdbc;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public AccountingFiscalYearService(JdbcTemplate jdbc, TenantContext tenantContext,
                                       CompanyContext companyContext) {
        this.jdbc = jdbc;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    @Transactional(readOnly = true)
    public FiscalYear get(int year) {
        Long tenant = tenantContext.getCurrentTenantId();
        Long company = companyContext.requireCurrentCompanyId();
        return new FiscalYear(year, read(jdbc, tenant, company, year, false));
    }


    /**
     * Explicitly creates an OPEN calendar year, with its initial audit event.
     * An already configured year is never modified, including CLOSED years.
     * All annual writers must acquire the same exclusive company lock before
     * touching fiscal-year rows. Posting holds a shared lock on that company.
     */
    @Transactional
    public boolean create(int year, String reason) {
        return createInternal(year, reason, null, null, false);
    }

    @Transactional
    public boolean createForScope(int year, String reason, Long expectedTenant, Long expectedCompany) {
        return createInternal(year, reason, expectedTenant, expectedCompany, true);
    }

    private boolean createInternal(int year, String reason, Long expectedTenant,
                                   Long expectedCompany, boolean checkExpectedScope) {
        var user = tenantContext.getCurrentUserOrNull();
        if (user == null || user.getUserId() == null || user.getUserId() <= 0
                || user.getAuthorities().stream().noneMatch(r -> "ROLE_ADMIN".equals(r.getAuthority()))) {
            throw new AccessDeniedException("Solo un amministratore può creare un esercizio contabile.");
        }
        Long tenant = tenantContext.getCurrentTenantId();
        Long company = companyContext.requireCurrentCompanyId();
        if (tenant == null || tenant <= 0 || !tenant.equals(user.getTenantId())) {
            throw new AccessDeniedException("Organizzazione non autorizzata.");
        }
        if (company == null || company <= 0) {
            throw new BusinessException("Società contabile non disponibile.");
        }
        if (checkExpectedScope && (!tenant.equals(expectedTenant) || !company.equals(expectedCompany))) {
            throw new BusinessException("La società attiva è cambiata. Ricarica la pagina.");
        }
        if (year < 1000 || year > 9999) {
            throw new BusinessException("Indica un anno da 1000 a 9999.");
        }
        String explanation = reason == null ? "" : reason.strip();
        if (explanation.isBlank() || explanation.length() > 500) {
            throw new BusinessException("Indica una motivazione da 1 a 500 caratteri.");
        }
        String actor = user.getEmail() == null ? "" : user.getEmail().strip();
        if (actor.isBlank() || actor.length() > 255) {
            throw new BusinessException("Identità dell'operatore non valida.");
        }
        List<Long> companies = jdbc.queryForList("""
                SELECT id FROM company WHERE tenant_id=? AND id=? FOR UPDATE
                """, Long.class, tenant, company);
        if (companies.size() != 1 || !company.equals(companies.get(0))) {
            throw new BusinessException("Società contabile non disponibile.");
        }
        if (read(jdbc, tenant, company, year, true) != State.NOT_CONFIGURED) {
            return false;
        }
        int inserted = jdbc.update("""
                INSERT INTO accounting_fiscal_year (tenant_id, company_id, fiscal_year, state, state_version)
                VALUES (?, ?, ?, 'OPEN', 0)
                """, tenant, company, year);
        if (inserted != 1) {
            throw new BusinessException("Creazione esercizio contabile non riuscita.");
        }
        int recorded = jdbc.update("""
                INSERT INTO accounting_fiscal_year_event
                    (tenant_id, company_id, fiscal_year, event_type, previous_state, new_state,
                     state_version, actor_user_id, actor_name, reason)
                VALUES (?, ?, ?, 'CREATED', NULL, 'OPEN', 0, ?, ?, ?)
                """, tenant, company, year, user.getUserId(), actor, explanation);
        if (recorded != 1) {
            throw new BusinessException("Registrazione evento esercizio contabile non riuscita.");
        }
        return true;
    }

    private record VersionedState(State state, long version) {}

    @Transactional
    public boolean changeStateForScope(int year, boolean closed, long expectedVersion,
                                       String reason, Long expectedTenant, Long expectedCompany) {
        var user = tenantContext.getCurrentUserOrNull();
        if (user == null || user.getUserId() == null || user.getUserId() <= 0
                || user.getAuthorities().stream().noneMatch(r -> "ROLE_ADMIN".equals(r.getAuthority()))) {
            throw new AccessDeniedException("Solo un amministratore può chiudere o riaprire un esercizio contabile.");
        }
        Long tenant = tenantContext.getCurrentTenantId();
        Long company = companyContext.requireCurrentCompanyId();
        if (tenant == null || tenant <= 0 || !tenant.equals(user.getTenantId())) {
            throw new AccessDeniedException("Organizzazione non autorizzata.");
        }
        if (company == null || company <= 0) {
            throw new BusinessException("Società contabile non disponibile.");
        }
        if (!tenant.equals(expectedTenant) || !company.equals(expectedCompany)) {
            throw new BusinessException("La società attiva è cambiata. Ricarica la pagina.");
        }
        if (year < 1000 || year > 9999) {
            throw new BusinessException("Indica un anno da 1000 a 9999.");
        }
        if (expectedVersion < 0) {
            throw new BusinessException("Versione dell'esercizio non valida. Ricarica la pagina.");
        }
        String explanation = reason == null ? "" : reason.strip();
        if (explanation.isBlank() || explanation.length() > 500) {
            throw new BusinessException("Indica una motivazione da 1 a 500 caratteri.");
        }
        String actor = user.getEmail() == null ? "" : user.getEmail().strip();
        if (actor.isBlank() || actor.length() > 255) {
            throw new BusinessException("Identità dell'operatore non valida.");
        }

        // The same company row serializes all monthly/annual writers against posting.
        List<Long> companies = jdbc.queryForList("""
                SELECT id FROM company WHERE tenant_id=? AND id=? FOR UPDATE
                """, Long.class, tenant, company);
        if (companies.size() != 1 || !company.equals(companies.getFirst())) {
            throw new BusinessException("Società contabile non disponibile.");
        }
        var rows = jdbc.query("""
                SELECT state, state_version FROM accounting_fiscal_year
                WHERE tenant_id=? AND company_id=? AND fiscal_year=? FOR UPDATE
                """, (rs, row) -> new VersionedState(persistedState(rs.getString("state")),
                        rs.getLong("state_version")), tenant, company, year);
        if (rows.size() != 1) {
            throw new BusinessException("Configura prima l'esercizio contabile.");
        }
        var current = rows.getFirst();
        if (current.version() < 0 || (current.version() == 0 && current.state() != State.OPEN)) {
            throw new BusinessException("Versione dell'esercizio contabile non valida.");
        }
        State target = closed ? State.CLOSED : State.OPEN;
        if (current.state() == target && (current.version() == expectedVersion
                || (current.version() > 0 && current.version() - 1 == expectedVersion))) {
            return false; // Exactly the same request, including an immediate repeat.
        }
        if (current.version() != expectedVersion) {
            throw new BusinessException("L'esercizio è cambiato. Ricarica la pagina.");
        }
        if (current.version() == Long.MAX_VALUE) {
            throw new BusinessException("Versione dell'esercizio contabile esaurita.");
        }
        if (closed) {
            var months = jdbc.query("""
                    SELECT month_start FROM accounting_period
                    WHERE tenant_id=? AND company_id=? AND month_start BETWEEN ? AND ? AND closed=TRUE
                    ORDER BY month_start FOR SHARE
                    """, (rs, row) -> rs.getObject("month_start", LocalDate.class),
                    tenant, company, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
            var required = IntStream.rangeClosed(1,12).mapToObj(m -> LocalDate.of(year,m,1)).toList();
            if (!required.equals(months)) {
                throw new BusinessException("Chiudi tutti i 12 periodi mensili prima di chiudere l'esercizio.");
            }
        }
        long next = current.version() + 1;
        int changed = jdbc.update("""
                UPDATE accounting_fiscal_year SET state=?, state_version=?
                WHERE tenant_id=? AND company_id=? AND fiscal_year=? AND state=? AND state_version=?
                """, target.name(), next, tenant, company, year, current.state().name(), current.version());
        if (changed != 1) {
            throw new BusinessException("Modifica esercizio contabile non riuscita.");
        }
        int recorded = jdbc.update("""
                INSERT INTO accounting_fiscal_year_event
                    (tenant_id, company_id, fiscal_year, event_type, previous_state, new_state,
                     state_version, actor_user_id, actor_name, reason)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, tenant, company, year, closed ? "CLOSED" : "REOPENED",
                current.state().name(), target.name(), next, user.getUserId(), actor, explanation);
        if (recorded != 1) {
            throw new BusinessException("Registrazione evento esercizio contabile non riuscita.");
        }
        return true;
    }

    // Only called by AccountingPeriodService while its shared company lock is held.
    static void requireOpenLocked(JdbcTemplate jdbc, Long tenant, Long company, int year) {
        if (read(jdbc, tenant, company, year, true) == State.CLOSED) {
            throw new BusinessException("L'esercizio contabile " + year + " è chiuso.");
        }
    }

    private static State read(JdbcTemplate jdbc, Long tenant, Long company, int year, boolean locking) {
        if (tenant == null || tenant <= 0 || company == null || company <= 0) {
            throw new BusinessException("Società contabile non disponibile.");
        }
        if (year < 1000 || year > 9999) {
            throw new BusinessException("Indica un anno da 1000 a 9999.");
        }
        List<String> rows = jdbc.queryForList(SELECT + (locking ? " FOR SHARE" : ""),
                String.class, tenant, company, year);
        if (rows.isEmpty()) return State.NOT_CONFIGURED;
        if (rows.size() == 1) {
            if ("OPEN".equals(rows.get(0))) return State.OPEN;
            if ("CLOSED".equals(rows.get(0))) return State.CLOSED;
        }
        // Never silently treat inconsistent persisted state as open.
        throw new BusinessException("Stato dell'esercizio contabile non valido.");
    }
}
