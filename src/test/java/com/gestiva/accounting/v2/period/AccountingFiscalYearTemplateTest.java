package com.gestiva.accounting.v2.period;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;
import static org.junit.jupiter.api.Assertions.*;

class AccountingFiscalYearTemplateTest {
    private static final String CREATE="action=\"/settings/accounting-fiscal-years\"";
    private static final String TRANSITION="action=\"/settings/accounting-fiscal-years/state\"";
    private static final String MONTHLY="action=\"/settings/accounting-periods\"";
    private static final String EVIL="<script>alert(1)</script>";

    private String render(AccountingFiscalYearService.State state, boolean admin, boolean history) {
        return render(state,admin,history,false);
    }

    private String render(AccountingFiscalYearService.State state, boolean admin, boolean history, boolean allClosed) {
        var selected=new AccountingFiscalYearService.FiscalYear(2027,state);
        var configured=selected.configured()?List.of(selected):List.<AccountingFiscalYearService.FiscalYear>of();
        var events=history?List.of(new AccountingFiscalYearService.FiscalEvent(state==AccountingFiscalYearService.State.CLOSED?"CLOSED":"CREATED",state==AccountingFiscalYearService.State.CLOSED?1:0,
                "synthetic@example.invalid",EVIL,LocalDateTime.of(2027,1,1,10,30))):
                List.<AccountingFiscalYearService.FiscalEvent>of();
        var overview=new AccountingFiscalYearService.Overview(2,4,selected,configured,events);
        var months=IntStream.rangeClosed(1,12)
                .mapToObj(m->new AccountingPeriodService.Period(YearMonth.of(2027,m),allClosed || m==2)).toList();
        var calendar=new AccountingPeriodService.Calendar(2027,months,List.of());
        try(var app=new StaticApplicationContext()){
            app.refresh();
            var resolver=new SpringResourceTemplateResolver();
            resolver.setApplicationContext(app);
            resolver.setPrefix("classpath:/templates/");
            resolver.setSuffix(".html");
            resolver.setTemplateMode("HTML");
            resolver.setCharacterEncoding("UTF-8");
            var engine=new SpringTemplateEngine();
            engine.setTemplateResolver(resolver);
            var servlet=new MockServletContext();
            var request=new MockHttpServletRequest(servlet,"GET","/v2/accounts/periods");
            var response=new MockHttpServletResponse();
            var context=new WebContext(JakartaServletWebApplication.buildApplication(servlet).buildExchange(request,response));
            context.setVariable("fiscalPage",overview);
            context.setVariable("calendar",calendar);
            context.setVariable("canManagePeriods",admin);
            context.setVariable("tenantId",2L);
            context.setVariable("activeMenu","accounting");
            context.setVariable("tenantSubscriptionActive",false);
            context.setVariable("tenantSubscriptionPlan","FREE");
            context.setVariable("_csrf",new DefaultCsrfToken("X-CSRF-TOKEN","_csrf","test-token"));
            return engine.process("accounting/v2/accounting-periods",context);
        }
    }

    @Test void adminSeesScopedCreateFormAndExistingMonthlyActions() {
        String html=render(AccountingFiscalYearService.State.NOT_CONFIGURED,true,false);
        assertAll(()->assertTrue(html.contains(CREATE)),
                ()->assertTrue(html.contains("name=\"tenantId\" value=\"2\"")),
                ()->assertTrue(html.contains("name=\"companyId\" value=\"4\"")),
                ()->assertTrue(html.contains("name=\"year\" value=\"2027\"")),
                ()->assertTrue(html.contains("Non configurato")),
                ()->assertTrue(html.contains(MONTHLY)),
                ()->assertTrue(html.contains("Crea esercizio")));
    }

    @Test void accountingViewerSeesNeitherMutationForm() {
        String html=render(AccountingFiscalYearService.State.NOT_CONFIGURED,false,false);
        assertTrue(html.contains("Non configurato"));
        assertFalse(html.contains(CREATE));
        assertFalse(html.contains(MONTHLY));
    }

    @Test void openConfiguredYearShowsEscapedEventHistoryNotCreation() {
        String html=render(AccountingFiscalYearService.State.OPEN,true,true);
        assertTrue(html.contains("Storico esercizio selezionato"));
        assertTrue(html.contains("Creazione"));
        assertTrue(html.contains("synthetic@example.invalid"));
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertFalse(html.contains(EVIL));
        assertTrue(html.contains("01/01/2027 10:30"));
        assertFalse(html.contains(CREATE));
        assertTrue(html.contains(MONTHLY));
    }

    @Test void closedYearWithoutAuditVersionHasNoMutationForms() {
        String html=render(AccountingFiscalYearService.State.CLOSED,true,false);
        assertTrue(html.contains("Registrazioni bloccate per l’intero esercizio"));
        assertTrue(html.contains("Chiuso"));
        assertFalse(html.contains(CREATE));
        assertFalse(html.contains("Riapri esercizio"));
        assertFalse(html.contains("Chiudi esercizio"));
        assertFalse(html.contains(TRANSITION));
        assertFalse(html.contains(MONTHLY));
    }

    @Test void openYearWithAllMonthsClosedShowsScopedCloseForm(){
        String html=render(AccountingFiscalYearService.State.OPEN,true,true,true);
        assertTrue(html.contains(TRANSITION));
        assertTrue(html.contains("Chiudi esercizio"));
        assertTrue(html.contains("name=\"version\" value=\"0\""));
        assertTrue(html.contains("name=\"tenantId\" value=\"2\""));
        assertTrue(html.contains("name=\"companyId\" value=\"4\""));
    }

    @Test void openYearWithOpenMonthsDoesNotShowCloseForm(){
        String html=render(AccountingFiscalYearService.State.OPEN,true,true);
        assertFalse(html.contains(TRANSITION));
        assertTrue(html.contains("chiudi tutti i 12 periodi mensili"));
    }

    @Test void closedYearShowsOnlyAnnualReopenForAdministrator(){
        String html=render(AccountingFiscalYearService.State.CLOSED,true,true,true);
        assertTrue(html.contains(TRANSITION));
        assertTrue(html.contains("Riapri esercizio"));
        assertTrue(html.contains("name=\"version\" value=\"1\""));
        assertFalse(html.contains(MONTHLY));
        assertFalse(render(AccountingFiscalYearService.State.CLOSED,false,true,true).contains(TRANSITION));
    }
}
