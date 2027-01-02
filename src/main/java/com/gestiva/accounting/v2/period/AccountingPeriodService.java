package com.gestiva.accounting.v2.period;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountingPeriodService {
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.ITALIAN);

    public record Period(YearMonth month, boolean closed) {
        public String label() { return month.format(MONTH); }
    }

    public record Event(YearMonth month, boolean closed, String actor, String reason, LocalDateTime at) {
        public String periodLabel() { return month.format(MONTH); }
    }

    public record Calendar(int year, List<Period> periods, List<Event> history) {
        public boolean allClosed() {
            return periods.size() == 12 && periods.stream().allMatch(Period::closed)
                    && periods.stream().map(Period::month).collect(Collectors.toSet())
                    .equals(IntStream.rangeClosed(1,12).mapToObj(m -> YearMonth.of(year,m)).collect(Collectors.toSet()));
        }
    }

    private record Scope(long tenant, long company) {}

    private final JdbcTemplate jdbc;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public AccountingPeriodService(JdbcTemplate jdbc, TenantContext tenantContext, CompanyContext companyContext) {
        this.jdbc = jdbc;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    @Transactional(readOnly = true)
    public Calendar calendar(int year) {
        return calendarInScope(year, scope());
    }

    @Transactional(readOnly = true)
    public Calendar calendarForScope(int year, long tenant, long company) {
        Scope current = scope();
        if (current.tenant() != tenant || current.company() != company) {
            throw new BusinessException("La società attiva è cambiata. Ricarica la pagina.");
        }
        return calendarInScope(year, current);
    }

    private Calendar calendarInScope(int year, Scope scope) {
        verifyYear(year);
        LocalDate first = LocalDate.of(year, 1, 1);
        LocalDate last = LocalDate.of(year, 12, 31);
        Set<YearMonth> closedMonths = jdbc.query("""
                SELECT month_start FROM accounting_period
                WHERE tenant_id=? AND company_id=? AND month_start BETWEEN ? AND ? AND closed=TRUE
                """, (rs, row) -> YearMonth.from(rs.getObject("month_start", LocalDate.class)),
                scope.tenant(), scope.company(), first, last).stream().collect(Collectors.toSet());
        var periods = IntStream.rangeClosed(1, 12).mapToObj(month -> YearMonth.of(year, month))
                .map(month -> new Period(month, closedMonths.contains(month))).toList();
        var history = jdbc.query("""
                SELECT month_start, closed, actor_name, reason, created_at FROM accounting_period_event
                WHERE tenant_id=? AND company_id=? AND month_start BETWEEN ? AND ?
                ORDER BY id DESC LIMIT 100
                """, (rs, row) -> new Event(YearMonth.from(rs.getObject("month_start", LocalDate.class)),
                        rs.getBoolean("closed"), rs.getString("actor_name"), rs.getString("reason"),
                        rs.getObject("created_at", LocalDateTime.class)),
                scope.tenant(), scope.company(), first, last);
        return new Calendar(year, periods, history);
    }

    @Transactional
    public boolean changeState(YearMonth month, boolean closed, String reason) {
        var user = tenantContext.getCurrentUserOrNull();
        if (user == null || user.getUserId() == null
                || user.getAuthorities().stream().noneMatch(role -> "ROLE_ADMIN".equals(role.getAuthority()))) {
            throw new AccessDeniedException("Solo un amministratore può chiudere o riaprire un periodo.");
        }
        verifyYear(month.getYear());
        String explanation = reason == null ? "" : reason.strip();
        if (explanation.isBlank() || explanation.length() > 500) {
            throw new BusinessException("Indica una motivazione da 1 a 500 caratteri.");
        }
        Scope scope = scope();
        if (!Long.valueOf(scope.tenant()).equals(user.getTenantId())) {
            throw new AccessDeniedException("Organizzazione non autorizzata.");
        }
        lockCompany(scope, true);
        if (!closed) {
            AccountingFiscalYearService.requireOpenLocked(jdbc, scope.tenant(), scope.company(), month.getYear());
        }
        LocalDate start = month.atDay(1);
        if (isClosed(scope, start) == closed) {
            return false;
        }
        jdbc.update("""
                INSERT INTO accounting_period (tenant_id, company_id, month_start, closed) VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE closed=?
                """, scope.tenant(), scope.company(), start, closed, closed);
        jdbc.update("""
                INSERT INTO accounting_period_event (tenant_id, company_id, month_start, closed, actor_user_id, actor_name, reason)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, scope.tenant(), scope.company(), start, closed, user.getUserId(), user.getEmail(), explanation);
        return true;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void requireOpen(Long tenantId, Long companyId, LocalDate date) {
        if (tenantId == null || companyId == null || date == null) {
            throw new BusinessException("Servono società e data per registrare la scrittura.");
        }
        verifyYear(date.getYear());
        Scope scope = new Scope(tenantId, companyId);
        // Keep the period stable until the posting commits, including months with no status row.
        lockCompany(scope, false);
        AccountingFiscalYearService.requireOpenLocked(jdbc, tenantId, companyId, date.getYear());
        YearMonth month = YearMonth.from(date);
        if (isClosed(scope, month.atDay(1))) {
            throw new BusinessException("Il periodo contabile di " + month.format(MONTH) + " è chiuso.");
        }
    }

    private boolean isClosed(Scope scope, LocalDate month) {
        return jdbc.query("""
                SELECT closed FROM accounting_period WHERE tenant_id=? AND company_id=? AND month_start=? FOR SHARE
                """, (rs, row) -> rs.getBoolean("closed"), scope.tenant(), scope.company(), month)
                .stream().findFirst().orElse(false);
    }

    private void lockCompany(Scope scope, boolean exclusive) {
        List<Long> companies = jdbc.queryForList("""
                SELECT id FROM company WHERE tenant_id=? AND id=?
                """ + (exclusive ? " FOR UPDATE" : " FOR SHARE"), Long.class, scope.tenant(), scope.company());
        if (companies.isEmpty()) {
            throw new BusinessException("Società contabile non disponibile.");
        }
    }

    private Scope scope() {
        return new Scope(tenantContext.getCurrentTenantId(), companyContext.requireCurrentCompanyId());
    }

    private static void verifyYear(int year) {
        if (year < 1000 || year > 9999) {
            throw new BusinessException("Indica un anno da 1000 a 9999.");
        }
    }
}
