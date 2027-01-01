package com.gestiva.accounting.v2.period;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AccountingFiscalYearServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final TenantContext tenants = mock(TenantContext.class);
    private final CompanyContext companies = mock(CompanyContext.class);
    private final AccountingFiscalYearService years = new AccountingFiscalYearService(jdbc, tenants, companies);
    private final AccountingPeriodService periods = new AccountingPeriodService(jdbc, tenants, companies);
    private static final LocalDate DATE = LocalDate.of(2026, 12, 31);

    @BeforeEach void scope() {
        when(tenants.getCurrentTenantId()).thenReturn(2L);
        when(companies.requireCurrentCompanyId()).thenReturn(4L);
    }

    private void state(String... states) {
        when(jdbc.queryForList(contains("FROM accounting_fiscal_year"), eq(String.class),
                eq(2L), eq(4L), eq(2026))).thenReturn(List.of(states));
    }

    private void company() {
        when(jdbc.queryForList(contains("FROM company"), eq(Long.class),
                eq(2L), eq(4L))).thenReturn(List.of(4L));
    }

    @Test void implicitYearIsDistinctAndCalendarBoundariesAreCorrect() {
        state();
        var year = years.get(2026);
        assertEquals(AccountingFiscalYearService.State.NOT_CONFIGURED, year.state());
        assertTrue(year.permitsPosting());
        assertEquals(LocalDate.of(2026, 1, 1), year.from());
        assertEquals(DATE, year.to());
        verify(jdbc).queryForList(argThat(s -> s.contains("accounting_fiscal_year")
                && !s.contains("FOR SHARE")), eq(String.class), eq(2L), eq(4L), eq(2026));
    }

    @Test void explicitOpenYear() {
        state("OPEN");
        var year = years.get(2026);
        assertEquals(AccountingFiscalYearService.State.OPEN, year.state());
        assertTrue(year.permitsPosting());
    }

    @Test void explicitClosedYear() {
        state("CLOSED");
        var year = years.get(2026);
        assertEquals(AccountingFiscalYearService.State.CLOSED, year.state());
        assertFalse(year.permitsPosting());
    }

    @Test void rejectsInvalidYearBeforeQuery() {
        assertThrows(BusinessException.class, () -> years.get(999));
        assertThrows(BusinessException.class, () -> years.get(10000));
        verifyNoInteractions(jdbc);
    }

    @Test void rejectsInvalidScopeBeforeQuery() {
        when(companies.requireCurrentCompanyId()).thenReturn(0L);
        assertThrows(BusinessException.class, () -> years.get(2026));
        verifyNoInteractions(jdbc);
    }

    @Test void inconsistentStateFailsClosed() {
        company();
        state("closed");
        assertThrows(BusinessException.class, () -> periods.requireOpen(2L, 4L, DATE));
        state("OPEN", "CLOSED");
        assertThrows(BusinessException.class, () -> years.get(2026));
    }

    @Test void closedYearBlocksEvenWithoutMonthlyRowAndLocksCompanyFirst() {
        company();
        state("CLOSED");
        assertThrows(BusinessException.class, () -> periods.requireOpen(2L, 4L, DATE));
        var order = inOrder(jdbc);
        order.verify(jdbc).queryForList(contains("FOR SHARE"), eq(Long.class), eq(2L), eq(4L));
        order.verify(jdbc).queryForList(argThat(s -> s.contains("accounting_fiscal_year")
                && s.contains("FOR SHARE")), eq(String.class), eq(2L), eq(4L), eq(2026));
        verifyNoMoreInteractions(jdbc);
    }

    @Test void missingYearKeepsLegacyMonthlyGuard() {
        company();
        state();
        assertDoesNotThrow(() -> periods.requireOpen(2L, 4L, DATE));
        verify(jdbc).query(contains("FROM accounting_period WHERE"),
                org.mockito.ArgumentMatchers.<RowMapper<Boolean>>any(),
                eq(2L), eq(4L), eq(DATE.withDayOfMonth(1)));
    }

    @Test void openYearDoesNotOverrideClosedMonth() {
        company();
        state("OPEN");
        when(jdbc.query(contains("FROM accounting_period WHERE"),
                org.mockito.ArgumentMatchers.<RowMapper<Boolean>>any(),
                eq(2L), eq(4L), eq(DATE.withDayOfMonth(1)))).thenReturn(List.of(true));
        assertThrows(BusinessException.class, () -> periods.requireOpen(2L, 4L, DATE));
    }

    @Test void missingCompanyPreventsAnnualLookup() {
        assertThrows(BusinessException.class, () -> periods.requireOpen(2L, 4L, DATE));
        verify(jdbc).queryForList(contains("FROM company"), eq(Long.class), eq(2L), eq(4L));
        verifyNoMoreInteractions(jdbc);
    }
}
