package com.gestiva.accounting.v2.period;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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
                           List<FiscalYear> configured, List<FiscalEvent> events) {}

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
