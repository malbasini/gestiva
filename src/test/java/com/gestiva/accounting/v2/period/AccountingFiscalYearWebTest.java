package com.gestiva.accounting.v2.period;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AccountingFiscalYearWebTest {
    private final JdbcTemplate jdbc=mock(JdbcTemplate.class);
    private final TenantContext tenants=mock(TenantContext.class,RETURNS_DEEP_STUBS);
    private final CompanyContext companies=mock(CompanyContext.class);
    private final AccountingFiscalYearService service=new AccountingFiscalYearService(jdbc,tenants,companies);
    private final AccountingPeriodService monthly=new AccountingPeriodService(jdbc,tenants,companies);
    private final AccountingFiscalYearService years=mock(AccountingFiscalYearService.class);
    private final AccountingPeriodService periods=mock(AccountingPeriodService.class);
    private final AccountingPeriodController controller=new AccountingPeriodController(periods,years);
    private final AccountingFiscalYearService.FiscalYear open=new AccountingFiscalYearService.FiscalYear(2026,AccountingFiscalYearService.State.OPEN);
    private final AccountingFiscalYearService.FiscalEvent created=new AccountingFiscalYearService.FiscalEvent("CREATED",0,"synthetic@example.invalid","test",LocalDateTime.of(2026,1,1,0,0));

    @BeforeEach void scope(){
        when(tenants.getCurrentTenantId()).thenReturn(2L);
        when(companies.requireCurrentCompanyId()).thenReturn(4L);
        var u=tenants.getCurrentUserOrNull();
        when(u.getUserId()).thenReturn(10L);
        when(u.getTenantId()).thenReturn(2L);
        when(u.getEmail()).thenReturn("synthetic@example.invalid");
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))).when(u).getAuthorities();
    }

    @Test void overviewUsesScopedConfiguredYearsAndEvents(){
        when(jdbc.query(contains("FROM accounting_fiscal_year\n"),
                org.mockito.ArgumentMatchers.<RowMapper<AccountingFiscalYearService.FiscalYear>>any(),
                eq(2L),eq(4L))).thenReturn(List.of(open));
        when(jdbc.query(contains("FROM accounting_fiscal_year_event"),
                org.mockito.ArgumentMatchers.<RowMapper<AccountingFiscalYearService.FiscalEvent>>any(),
                eq(2L),eq(4L),eq(2026))).thenReturn(List.of(created));
        var page=service.overview(2026);
        assertEquals(2L,page.tenantId());
        assertEquals(4L,page.companyId());
        assertEquals(open,page.selected());
        assertEquals(List.of(open),page.configured());
        assertEquals(List.of(created),page.events());
        assertEquals("Creazione",created.label());
    }

    @Test void overviewImplicitYearRemainsUnconfigured(){
        var page=service.overview(2027);
        assertFalse(page.selected().configured());
        assertTrue(page.selected().permitsPosting());
        assertEquals("Non configurato",page.selected().label());
    }

    @Test void overviewRejectsInvalidYear(){
        assertThrows(BusinessException.class,()->service.overview(999));
        verifyNoInteractions(jdbc);
    }

    @Test void staleCreationCompanyOrTenantRejectedBeforeSql(){
        assertThrows(BusinessException.class,()->service.createForScope(2026,"test",2L,5L));
        assertThrows(BusinessException.class,()->service.createForScope(2026,"test",3L,4L));
        assertThrows(BusinessException.class,()->service.createForScope(2026,"test",null,4L));
        verifyNoInteractions(jdbc);
    }

    @Test void scopedCreationStillEnforcesAdministrator(){
        var u=tenants.getCurrentUserOrNull();
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ACCOUNTING"))).when(u).getAuthorities();
        assertThrows(AccessDeniedException.class,()->service.createForScope(2026,"test",2L,4L));
        verifyNoInteractions(jdbc);
    }

    @Test void monthlyOverviewRejectsStaleScope(){
        assertThrows(BusinessException.class,()->monthly.calendarForScope(2026,2L,5L));
        verifyNoInteractions(jdbc);
    }

    @Test void selectedYearAndMonthlyCalendarShareSameScope(){
        var overview=new AccountingFiscalYearService.Overview(2,4,open,List.of(open),List.of(created));
        var calendar=new AccountingPeriodService.Calendar(2026,List.of(),List.of());
        when(years.overview(2026)).thenReturn(overview);
        when(periods.calendarForScope(2026,2,4)).thenReturn(calendar);
        var request=new MockHttpServletRequest();
        request.addUserRole("ADMIN");
        var model=new ExtendedModelMap();
        assertEquals("accounting/v2/accounting-periods",controller.calendar(2026,request,model));
        assertSame(overview,model.get("fiscalPage"));
        assertSame(calendar,model.get("calendar"));
        assertEquals(true,model.get("canManagePeriods"));
        verify(periods).calendarForScope(2026,2,4);
    }

    @Test void accountingViewerHasNoCreationControls(){
        when(years.overview(2026)).thenReturn(new AccountingFiscalYearService.Overview(2,4,open,List.of(open),List.of()));
        var model=new ExtendedModelMap();
        controller.calendar(2026,new MockHttpServletRequest(),model);
        assertEquals(false,model.get("canManagePeriods"));
    }

    @Test void successfulCreationRedirectsToSelectedYear(){
        when(years.createForScope(2027,"test",2L,4L)).thenReturn(true);
        var redirect=new RedirectAttributesModelMap();
        assertEquals("redirect:/v2/accounts/periods",controller.createFiscalYear(2027,2L,4L,"test",redirect));
        assertEquals("2027",redirect.get("year"));
        assertEquals("Esercizio contabile creato.",redirect.getFlashAttributes().get("successMessage"));
        verify(years).createForScope(2027,"test",2L,4L);
    }

    @Test void staleCreationReturnsErrorAndInvalidYearDoesNotPoisonRedirect(){
        when(years.createForScope(999,"test",2L,4L)).thenThrow(new BusinessException("Anno non valido"));
        var redirect=new RedirectAttributesModelMap();
        controller.createFiscalYear(999,2L,4L,"test",redirect);
        assertFalse(redirect.containsAttribute("year"));
        assertEquals("Anno non valido",redirect.getFlashAttributes().get("errorMessage"));
    }

    @Test void duplicateCreationDoesNotReportNewCreation(){
        var redirect=new RedirectAttributesModelMap();
        controller.createFiscalYear(2026,2L,4L,"test",redirect);
        assertEquals("Esercizio già configurato; nessuna modifica.",redirect.getFlashAttributes().get("successMessage"));
    }

    @Test void accessDeniedIsNotSwallowedByController(){
        when(years.createForScope(2027,"test",2L,4L)).thenThrow(new AccessDeniedException("Denied"));
        assertThrows(AccessDeniedException.class,()->controller.createFiscalYear(2027,2L,4L,"test",new RedirectAttributesModelMap()));
    }

    @Test void duplicateTransitionDoesNotReportNewClosure(){
        var redirect=new RedirectAttributesModelMap();
        controller.changeFiscalYear(2026,true,0L,2L,4L,"test",redirect);
        assertEquals("Esercizio già chiuso; nessuna modifica.",redirect.getFlashAttributes().get("successMessage"));
    }

    @Test void transitionBusinessErrorMaintainsSelectedYear(){
        when(years.changeStateForScope(2026,true,0L,"test",2L,4L)).thenThrow(new BusinessException("Periodi aperti"));
        var redirect=new RedirectAttributesModelMap();
        assertEquals("redirect:/v2/accounts/periods",controller.changeFiscalYear(2026,true,0L,2L,4L,"test",redirect));
        assertEquals("2026",redirect.get("year"));
        assertEquals("Periodi aperti",redirect.getFlashAttributes().get("errorMessage"));
    }

    @Test void transitionAccessDeniedIsNotSwallowed(){
        when(years.changeStateForScope(2026,false,1L,"test",2L,4L)).thenThrow(new AccessDeniedException("Denied"));
        assertThrows(AccessDeniedException.class,()->controller.changeFiscalYear(2026,false,1L,2L,4L,"test",new RedirectAttributesModelMap()));
    }
}
