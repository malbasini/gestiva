package com.gestiva.config;

import com.gestiva.accounting.v2.period.*;
import com.gestiva.security.auth.CustomUserDetailsService;
import com.gestiva.security.auth.TenantUsernamePasswordAuthenticationFilter;
import org.junit.jupiter.api.*;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import javax.sql.DataSource;
import java.util.HashMap;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AccountingFiscalYearSecurityMvcTest {
    private static final String PAGE="/v2/accounts/periods";
    private static final String CREATE="/settings/accounting-fiscal-years";
    private StaticApplicationContext applicationContext;
    private DataSource dataSource;
    private AccountingFiscalYearService years;
    private AccountingPeriodService periods;
    private MockMvc mvc;

    @BeforeEach void setup() throws Exception {
        years=mock(AccountingFiscalYearService.class);
        periods=mock(AccountingPeriodService.class);
        dataSource=mock(DataSource.class);
        var selected=new AccountingFiscalYearService.FiscalYear(2027,AccountingFiscalYearService.State.NOT_CONFIGURED);
        when(years.overview(2027)).thenReturn(new AccountingFiscalYearService.Overview(2,4,selected,List.of(),List.of()));
        when(periods.calendarForScope(2027,2,4)).thenReturn(new AccountingPeriodService.Calendar(2027,List.of(),List.of()));
        when(years.createForScope(2027,"synthetic",2L,4L)).thenReturn(true);

        var userDetails=mock(CustomUserDetailsService.class);
        var provider=mock(AuthenticationProvider.class);
        var remember=mock(RememberMeServices.class);
        var security=new SecurityConfig(userDetails,dataSource);
        TenantUsernamePasswordAuthenticationFilter login=security.tenantUsernamePasswordAuthenticationFilter(
                authentication->authentication,remember);
        ObjectPostProcessor<Object> postProcessor=new ObjectPostProcessor<>(){
            @Override public <O> O postProcess(O object){return object;}
        };
        var auth=new AuthenticationManagerBuilder(postProcessor);
        applicationContext=new StaticApplicationContext();
        applicationContext.refresh();
        var shared=new HashMap<Class<?>,Object>();
        shared.put(org.springframework.context.ApplicationContext.class,applicationContext);
        var http=new HttpSecurity(postProcessor,auth,shared);
        http.securityContext(c->c.securityContextRepository(
                new org.springframework.security.web.context.HttpSessionSecurityContextRepository()));
        // Manually created HttpSecurity lacks the servlet API configuration
        // normally installed by HttpSecurityConfiguration.
        http.servletApi(org.springframework.security.config.Customizer.withDefaults());
        SecurityFilterChain chain=security.securityFilterChain(http,login,provider,remember);
        org.junit.jupiter.api.Assertions.assertEquals(1L,chain.getFilters().stream()
                .filter(org.springframework.security.web.servletapi.SecurityContextHolderAwareRequestFilter.class::isInstance)
                .count(),"Exactly one servlet role bridge must be present");
        // The identity ObjectPostProcessor above deliberately skips Spring bean lifecycle.
        // Initialize the actual framework filter, not a simulated role or request.
        var servletBridge=chain.getFilters().stream()
                .filter(org.springframework.security.web.servletapi.SecurityContextHolderAwareRequestFilter.class::isInstance)
                .map(org.springframework.security.web.servletapi.SecurityContextHolderAwareRequestFilter.class::cast)
                .findFirst().orElseThrow();
        servletBridge.afterPropertiesSet();
        mvc=MockMvcBuilders.standaloneSetup(new AccountingPeriodController(periods,years))
                .apply(springSecurity(new FilterChainProxy(chain))).build();
    }

    @AfterEach void cleanup() throws Exception {
        verify(dataSource,never()).getConnection();
        if(applicationContext!=null)applicationContext.close();
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequestBuilder create() {
        return post(CREATE).param("year","2027").param("tenantId","2")
                .param("companyId","4").param("reason","synthetic");
    }

    @Test void adminCanViewPage() throws Exception {
        mvc.perform(get(PAGE).param("year","2027").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(view().name("accounting/v2/accounting-periods"))
                .andExpect(model().attribute("canManagePeriods",true));
        verify(years).overview(2027);
        verify(periods).calendarForScope(2027,2,4);
    }

    @Test void accountingCanViewButNotManage() throws Exception {
        mvc.perform(get(PAGE).param("year","2027").with(user("accounting").roles("ACCOUNTING")))
                .andExpect(status().isOk()).andExpect(model().attribute("canManagePeriods",false));
        verify(years).overview(2027);
    }

    @Test void salesCannotViewPage() throws Exception {
        mvc.perform(get(PAGE).param("year","2027").with(user("sales").roles("SALES")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(years,periods);
    }

    @Test void adminWithCsrfCanCreate() throws Exception {
        mvc.perform(create().with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/v2/accounts/periods?year=2027"))
                .andExpect(flash().attributeExists("successMessage"));
        verify(years).createForScope(2027,"synthetic",2L,4L);
    }

    @Test void accountingWithCsrfCannotCreate() throws Exception {
        mvc.perform(create().with(user("accounting").roles("ACCOUNTING")).with(csrf()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(years,periods);
    }

    @Test void adminWithoutCsrfCannotCreate() throws Exception {
        mvc.perform(create().with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(years,periods);
    }

    @Test void adminWithInvalidCsrfCannotCreate() throws Exception {
        mvc.perform(create().with(user("admin").roles("ADMIN")).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(years,periods);
    }

    @Test void anonymousWithCsrfCannotCreate() throws Exception {
        mvc.perform(create().with(csrf()))
                .andExpect(status().is3xxRedirection());
        verifyNoInteractions(years,periods);
    }

    private MockHttpServletRequestBuilder transition(boolean closed) {
        return post("/settings/accounting-fiscal-years/state").param("year","2027")
                .param("closed",Boolean.toString(closed)).param("version","0").param("tenantId","2")
                .param("companyId","4").param("reason","synthetic");
    }

    @Test void adminWithCsrfCanClose() throws Exception {
        when(years.changeStateForScope(2027,true,0L,"synthetic",2L,4L)).thenReturn(true);
        mvc.perform(transition(true).with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/v2/accounts/periods?year=2027"))
                .andExpect(flash().attribute("successMessage","Esercizio contabile chiuso."));
        verify(years).changeStateForScope(2027,true,0L,"synthetic",2L,4L);
    }

    @Test void accountingCannotReopenEvenWithCsrf() throws Exception {
        mvc.perform(transition(false).with(user("accounting").roles("ACCOUNTING")).with(csrf()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(years,periods);
    }

    @Test void adminWithoutCsrfCannotClose() throws Exception {
        mvc.perform(transition(true).with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        verifyNoInteractions(years,periods);
    }

    @Test void adminWithInvalidCsrfCannotReopen() throws Exception {
        mvc.perform(transition(false).with(user("admin").roles("ADMIN")).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(years,periods);
    }

    @Test void adminWithCsrfCanReopen() throws Exception {
        when(years.changeStateForScope(2027,false,0L,"synthetic",2L,4L)).thenReturn(true);
        mvc.perform(transition(false).with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attribute("successMessage","Esercizio contabile riaperto."));
        verify(years).changeStateForScope(2027,false,0L,"synthetic",2L,4L);
    }
}
