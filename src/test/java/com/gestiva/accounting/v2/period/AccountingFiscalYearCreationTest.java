package com.gestiva.accounting.v2.period;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AccountingFiscalYearCreationTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final TenantContext tenants = mock(TenantContext.class, RETURNS_DEEP_STUBS);
    private final CompanyContext companies = mock(CompanyContext.class);
    private final AccountingFiscalYearService years = new AccountingFiscalYearService(jdbc, tenants, companies);
    private static final String ACTOR = "admin@example.invalid";
    private static final String REASON = "Apertura esercizio";
    private static final String YEAR_SQL = "INSERT INTO accounting_fiscal_year (";
    private static final String EVENT_SQL = "INSERT INTO accounting_fiscal_year_event";

    @BeforeEach void scope() {
        when(tenants.getCurrentTenantId()).thenReturn(2L);
        when(companies.requireCurrentCompanyId()).thenReturn(4L);
        var user = tenants.getCurrentUserOrNull();
        when(user.getUserId()).thenReturn(10L);
        when(user.getTenantId()).thenReturn(2L);
        when(user.getEmail()).thenReturn(ACTOR);
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))).when(user).getAuthorities();
    }

    private void lock() {
        when(jdbc.queryForList(contains("FOR UPDATE"), eq(Long.class), eq(2L), eq(4L)))
                .thenReturn(List.of(4L));
    }

    private void state(String... states) {
        when(jdbc.queryForList(contains("FROM accounting_fiscal_year"), eq(String.class),
                eq(2L), eq(4L), eq(2026))).thenReturn(List.of(states));
    }

    private void insert(int rows) {
        when(jdbc.update(contains(YEAR_SQL), eq(2L), eq(4L), eq(2026))).thenReturn(rows);
    }

    private void event(int rows) {
        when(jdbc.update(contains(EVENT_SQL), eq(2L), eq(4L), eq(2026),
                eq(10L), eq(ACTOR), eq(REASON))).thenReturn(rows);
    }

    private void noWrites() {
        // The only permitted JDBC calls in an idempotent creation are these reads.
        verify(jdbc).queryForList(contains("FOR UPDATE"), eq(Long.class), eq(2L), eq(4L));
        verify(jdbc).queryForList(contains("FROM accounting_fiscal_year"),
                eq(String.class), eq(2L), eq(4L), eq(2026));
        verifyNoMoreInteractions(jdbc);
    }

    @Test void createsYearThenAuditUnderExclusiveCompanyLock() {
        lock(); state(); insert(1); event(1);
        assertTrue(years.create(2026, "  " + REASON + "  "));
        var order = inOrder(jdbc);
        order.verify(jdbc).queryForList(argThat(s -> s.contains("FROM company") && s.contains("FOR UPDATE")),
                eq(Long.class), eq(2L), eq(4L));
        order.verify(jdbc).queryForList(argThat(s -> s.contains("FROM accounting_fiscal_year") && s.contains("FOR SHARE")),
                eq(String.class), eq(2L), eq(4L), eq(2026));
        order.verify(jdbc).update(argThat(s -> s.contains(YEAR_SQL) && s.contains("'OPEN', 0")),
                eq(2L), eq(4L), eq(2026));
        order.verify(jdbc).update(argThat(s -> s.contains(EVENT_SQL) && s.contains("'CREATED', NULL, 'OPEN', 0")),
                eq(2L), eq(4L), eq(2026), eq(10L), eq(ACTOR), eq(REASON));
        verifyNoMoreInteractions(jdbc);
    }

    @Test void existingOpenYearIsIdempotent() {
        lock(); state("OPEN");
        assertFalse(years.create(2026, REASON));
        noWrites();
    }

    @Test void existingClosedYearCannotBeReopenedByCreate() {
        lock(); state("CLOSED");
        assertFalse(years.create(2026, REASON));
        noWrites();
    }

    @Test void rejectsAnonymousUser() {
        when(tenants.getCurrentUserOrNull()).thenReturn(null);
        assertThrows(AccessDeniedException.class, () -> years.create(2026, REASON));
        verifyNoInteractions(jdbc);
    }

    @Test void rejectsNonAdmin() {
        var user = tenants.getCurrentUserOrNull();
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ACCOUNTING")))
                .when(user).getAuthorities();
        assertThrows(AccessDeniedException.class, () -> years.create(2026, REASON));
        verifyNoInteractions(jdbc);
    }

    @Test void rejectsForeignTenant() {
        when(tenants.getCurrentUserOrNull().getTenantId()).thenReturn(3L);
        assertThrows(AccessDeniedException.class, () -> years.create(2026, REASON));
        verifyNoInteractions(jdbc);
    }

    @Test void rejectsInvalidYear() {
        assertThrows(BusinessException.class, () -> years.create(999, REASON));
        assertThrows(BusinessException.class, () -> years.create(10000, REASON));
        verifyNoInteractions(jdbc);
    }

    @Test void rejectsMissingOrTooLongReason() {
        assertThrows(BusinessException.class, () -> years.create(2026, null));
        assertThrows(BusinessException.class, () -> years.create(2026, "   "));
        assertThrows(BusinessException.class, () -> years.create(2026, "x".repeat(501)));
        verifyNoInteractions(jdbc);
    }

    @Test void rejectsInvalidActor() {
        when(tenants.getCurrentUserOrNull().getEmail()).thenReturn(" ");
        assertThrows(BusinessException.class, () -> years.create(2026, REASON));
        when(tenants.getCurrentUserOrNull().getUserId()).thenReturn(0L);
        assertThrows(AccessDeniedException.class, () -> years.create(2026, REASON));
        verifyNoInteractions(jdbc);
    }

    @Test void rejectsMissingCompanyBeforeReadingYear() {
        assertThrows(BusinessException.class, () -> years.create(2026, REASON));
        verify(jdbc).queryForList(contains("FOR UPDATE"), eq(Long.class), eq(2L), eq(4L));
        verifyNoMoreInteractions(jdbc);
    }

    @Test void rejectsUnexpectedInsertCountBeforeAudit() {
        lock(); state(); insert(0);
        assertThrows(BusinessException.class, () -> years.create(2026, REASON));
        noExtraAfterInsert();
    }

    private void noExtraAfterInsert() {
        verify(jdbc).queryForList(contains("FOR UPDATE"), eq(Long.class), eq(2L), eq(4L));
        verify(jdbc).queryForList(contains("FROM accounting_fiscal_year"),
                eq(String.class), eq(2L), eq(4L), eq(2026));
        verify(jdbc).update(contains(YEAR_SQL), eq(2L), eq(4L), eq(2026));
        verifyNoMoreInteractions(jdbc);
    }

    @Test void auditCountFailureIsNotSwallowed() {
        lock(); state(); insert(1); event(0);
        assertThrows(BusinessException.class, () -> years.create(2026, REASON));
        verify(jdbc).update(contains(EVENT_SQL), eq(2L), eq(4L), eq(2026), eq(10L), eq(ACTOR), eq(REASON));
    }

    @Test void auditSqlFailurePropagates() {
        lock(); state(); insert(1);
        when(jdbc.update(contains(EVENT_SQL), eq(2L), eq(4L), eq(2026),
                eq(10L), eq(ACTOR), eq(REASON))).thenThrow(new DataIntegrityViolationException("synthetic"));
        assertThrows(DataIntegrityViolationException.class, () -> years.create(2026, REASON));
    }

    @Test void createIsTransactionalAndNotReadOnly() throws Exception {
        var tx = AccountingFiscalYearService.class.getMethod("create", int.class, String.class)
                .getAnnotation(Transactional.class);
        assertNotNull(tx);
        assertFalse(tx.readOnly());
    }
}
