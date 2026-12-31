package com.gestiva.config;

import com.gestiva.security.auth.CustomUserDetailsService;
import com.gestiva.security.auth.TenantUsernamePasswordAuthenticationFilter;

import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.context.support.StaticApplicationContext;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.RememberMeAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;

import org.springframework.security.web.authentication.AbstractAuthenticationProcessingFilter;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import org.springframework.security.web.authentication.rememberme.PersistentRememberMeToken;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.security.web.authentication.rememberme.RememberMeAuthenticationFilter;

import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;

import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SecurityRememberMeFilterChainTest {

    private static final String KEY =
            "synthetic-filter-chain-key-00000001";

    private static final String TENANT = "synthetic-tenant";

    private static final String EMAIL = "synthetic@example.invalid";

    private static final String USER = TENANT + "|" + EMAIL;

    private static final String PASSWORD = "synthetic-only";

    private static final String PROTECTED = "/accounting/";

    private static final String COOKIE = "remember-me";

    private static final int VALIDITY = 48 * 60 * 60;

    private DataSource dataSource;

    private CustomUserDetailsService users;

    private PersistentTokenRepository repository;

    private RememberMeServices rememberMe;

    private AuthenticationProvider provider;

    private TenantUsernamePasswordAuthenticationFilter loginFilter;

    private StaticApplicationContext context;

    private SecurityFilterChain chain;

    private FilterChainProxy proxy;

    private final AtomicReference<PersistentRememberMeToken> stored =
            new AtomicReference<>();

    private record Exchange(
            MockHttpServletRequest request,
            MockHttpServletResponse response,
            Authentication authentication,
            CsrfToken csrf,
            boolean reached
    ) {}

    @BeforeEach
    void prepare() throws Exception {

        SecurityContextHolder.clearContext();

        dataSource = mock(DataSource.class);
        users = mock(CustomUserDetailsService.class);
        repository = mock(PersistentTokenRepository.class);
        provider = mock(AuthenticationProvider.class);

        UserDetails user = User.withUsername(USER)
                .password("{noop}" + PASSWORD)
                .roles("ACCOUNTING")
                .build();

        when(users.loadUserByUsername(USER)).thenReturn(user);

        when(provider.supports(
                UsernamePasswordAuthenticationToken.class
        )).thenReturn(true);

        when(provider.authenticate(any(Authentication.class)))
                .thenAnswer(invocation -> {

                    Authentication input = invocation.getArgument(0);

                    if (!USER.equals(input.getName())
                            || !PASSWORD.equals(input.getCredentials())) {
                        throw new BadCredentialsException(
                                "Unexpected synthetic login identity"
                        );
                    }

                    return new UsernamePasswordAuthenticationToken(
                            user,
                            null,
                            user.getAuthorities()
                    );
                });

        doAnswer(invocation -> {
            assertNull(stored.get(), "Duplicate persistent token");
            stored.set(invocation.getArgument(0));
            return null;
        }).when(repository).createNewToken(
                any(PersistentRememberMeToken.class)
        );

        when(repository.getTokenForSeries(anyString()))
                .thenAnswer(invocation -> {
                    PersistentRememberMeToken current = stored.get();

                    return current != null
                            && current.getSeries().equals(
                                    invocation.getArgument(0))
                            ? current : null;
                });

        doAnswer(invocation -> {
            PersistentRememberMeToken current = stored.get();

            assertNotNull(current);

            assertEquals(
                    current.getSeries(),
                    invocation.getArgument(0)
            );

            stored.set(new PersistentRememberMeToken(
                    current.getUsername(),
                    invocation.getArgument(0),
                    invocation.getArgument(1),
                    invocation.getArgument(2)
            ));

            return null;
        }).when(repository).updateToken(
                anyString(), anyString(), any(Date.class)
        );

        doAnswer(invocation -> {
            assertEquals(USER, invocation.getArgument(0));
            stored.set(null);
            return null;
        }).when(repository).removeUserTokens(anyString());

        SecurityConfig configuration =
                new SecurityConfig(users, dataSource);

        rememberMe = configuration.rememberMeServices(
                users,
                repository,
                KEY
        );

        loginFilter =
                configuration.tenantUsernamePasswordAuthenticationFilter(
                        new ProviderManager(provider),
                        rememberMe
                );

        ObjectPostProcessor<Object> postProcessor =
                new ObjectPostProcessor<>() {
                    @Override
                    public <O> O postProcess(O object) {
                        return object;
                    }
                };

        AuthenticationManagerBuilder builder =
                new AuthenticationManagerBuilder(postProcessor);

        context = new StaticApplicationContext();
        context.refresh();

        HashMap<Class<?>, Object> sharedObjects = new HashMap<>();

        sharedObjects.put(
                org.springframework.context.ApplicationContext.class,
                context
        );

        HttpSecurity http = new HttpSecurity(
                postProcessor,
                builder,
                sharedObjects
        );

        http.securityContext(securityContext ->
                securityContext.securityContextRepository(
                        new HttpSessionSecurityContextRepository()
                )
        );

        http.anonymous(Customizer.withDefaults());

        http.requestCache(Customizer.withDefaults());

        chain = configuration.securityFilterChain(
                http,
                loginFilter,
                provider,
                rememberMe
        );

        proxy = new FilterChainProxy(chain);
    }

    @AfterEach
    void cleanup() throws Exception {

        try {
            verifyNoInteractions(dataSource);
        } finally {
            SecurityContextHolder.clearContext();

            if (context != null) {
                context.close();
            }
        }
    }

    private MockHttpServletRequest request(
            String method,
            String path,
            MockHttpSession session,
            Cookie cookie
    ) {

        MockHttpServletRequest request =
                new MockHttpServletRequest(method, path);

        request.setServletPath(path);

        if (session != null) {
            request.setSession(session);
        }

        if (cookie != null) {
            request.setCookies(cookie);
        }

        return request;
    }

    private Exchange execute(MockHttpServletRequest request)
            throws Exception {

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        AtomicReference<Authentication> authentication =
                new AtomicReference<>();

        AtomicReference<CsrfToken> csrf =
                new AtomicReference<>();

        java.util.concurrent.atomic.AtomicBoolean reached =
                new java.util.concurrent.atomic.AtomicBoolean();

        SecurityContextHolder.clearContext();

        try {

            proxy.doFilter(request, response, (req, res) -> {

                reached.set(true);

                authentication.set(
                        SecurityContextHolder.getContext()
                                .getAuthentication()
                );

                CsrfToken token = (CsrfToken)
                        req.getAttribute(CsrfToken.class.getName());

                if (token != null) {
                    token.getToken();
                    csrf.set(token);
                }
            });

            return new Exchange(
                    request,
                    response,
                    authentication.get(),
                    csrf.get(),
                    reached.get()
            );

        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private Exchange login(boolean remember) throws Exception {

        MockHttpServletRequest request =
                request("POST", "/login", null, null);

        request.setParameter("tenantSlug", TENANT);
        request.setParameter("email", EMAIL);
        request.setParameter("password", PASSWORD);

        if (remember) {
            request.setParameter("rememberMe", "on");
        }

        Exchange result = execute(request);

        assertEquals(302, result.response().getStatus());
        assertEquals("/", result.response().getRedirectedUrl());

        assertFalse(result.reached());

        assertNotNull(result.request().getSession(false));

        verify(provider, times(1)).authenticate(
                argThat(authentication ->
                        authentication != null
                        && USER.equals(authentication.getName()))
        );

        return result;
    }

    private MockHttpSession session(Exchange exchange) {

        return (MockHttpSession)
                exchange.request().getSession(false);
    }

    private Cookie persistentCookie(Exchange exchange) {

        Cookie cookie = exchange.response().getCookie(COOKIE);

        assertNotNull(cookie);
        assertEquals(VALIDITY, cookie.getMaxAge());

        return cookie;
    }

    private void assertAuthenticated(Exchange exchange) {

        assertTrue(exchange.reached());

        assertEquals(200, exchange.response().getStatus());

        assertNotNull(exchange.authentication());

        assertTrue(exchange.authentication().isAuthenticated());

        assertEquals(USER, exchange.authentication().getName());
    }

    @Test
    void SEC11_loginWithoutRememberMeCreatesNoToken()
            throws Exception {

        Exchange login = login(false);

        assertNull(login.response().getCookie(COOKIE));

        Exchange page = execute(request(
                "GET", PROTECTED, session(login), null
        ));

        assertAuthenticated(page);

        assertNull(stored.get());
        verifyNoInteractions(repository);
    }

    @Test
    void SEC12_loginWithRememberMeCreatesExactlyOneToken()
            throws Exception {

        Exchange login = login(true);

        persistentCookie(login);

        assertNotNull(stored.get());

        assertEquals(USER, stored.get().getUsername());

        verify(repository, times(1))
                .createNewToken(any(PersistentRememberMeToken.class));

        verifyNoMoreInteractions(repository);
    }

    @Test
    void SEC13_activeSessionDoesNotRotateToken()
            throws Exception {

        Exchange login = login(true);

        Cookie cookie = persistentCookie(login);

        PersistentRememberMeToken original = stored.get();

        clearInvocations(repository);

        Exchange page = execute(request(
                "GET", PROTECTED, session(login), cookie
        ));

        assertAuthenticated(page);

        assertFalse(
                page.authentication()
                        instanceof RememberMeAuthenticationToken
        );

        assertSame(original, stored.get());

        assertNull(page.response().getCookie(COOKIE));

        verifyNoInteractions(repository);
    }

    @Test
    void SEC14_newSessionWithCookieRotatesTokenOnce()
            throws Exception {

        Exchange login = login(true);

        Cookie cookie = persistentCookie(login);

        PersistentRememberMeToken original = stored.get();

        clearInvocations(repository);

        Exchange page = execute(request(
                "GET", PROTECTED, null, cookie
        ));

        assertAuthenticated(page);

        assertInstanceOf(
                RememberMeAuthenticationToken.class,
                page.authentication()
        );

        Cookie renewed = persistentCookie(page);

        assertNotEquals(cookie.getValue(), renewed.getValue());

        assertEquals(original.getSeries(), stored.get().getSeries());

        assertEquals(USER, stored.get().getUsername());

        assertNotEquals(
                original.getTokenValue(),
                stored.get().getTokenValue()
        );

        verify(repository, times(1))
                .getTokenForSeries(original.getSeries());

        verify(repository, times(1))
                .updateToken(
                        eq(original.getSeries()),
                        anyString(),
                        any(Date.class)
                );

        verifyNoMoreInteractions(repository);
    }

    @Test
    void SEC15_expiredCookieCannotAuthenticate()
            throws Exception {

        Exchange login = login(true);

        Cookie cookie = persistentCookie(login);

        PersistentRememberMeToken original = stored.get();

        stored.set(new PersistentRememberMeToken(
                original.getUsername(),
                original.getSeries(),
                original.getTokenValue(),
                new Date(
                        System.currentTimeMillis()
                        - 49L * 60 * 60 * 1000
                )
        ));

        clearInvocations(repository);

        Exchange page = execute(request(
                "GET", PROTECTED, null, cookie
        ));

        assertFalse(page.reached());

        assertEquals(302, page.response().getStatus());

        assertNotNull(page.response().getRedirectedUrl());

        assertTrue(
                page.response().getRedirectedUrl().endsWith("/login")
        );

        Cookie cancelled = page.response().getCookie(COOKIE);

        assertNotNull(cancelled);
        assertEquals(0, cancelled.getMaxAge());

        verify(repository, times(1))
                .getTokenForSeries(original.getSeries());

        verify(repository, never())
                .updateToken(anyString(), anyString(), any(Date.class));

        verify(repository, never())
                .createNewToken(any());
    }

    @Test
    void SEC16_logoutRevokesPersistentToken()
            throws Exception {

        Exchange login = login(true);

        Cookie cookie = persistentCookie(login);

        MockHttpSession session = session(login);

        Exchange page = execute(request(
                "GET", PROTECTED, session, cookie
        ));

        assertAuthenticated(page);

        assertNotNull(page.csrf());

        clearInvocations(repository);

        MockHttpServletRequest logout =
                request("POST", "/logout", session, cookie);

        logout.setParameter(
                page.csrf().getParameterName(),
                page.csrf().getToken()
        );

        Exchange result = execute(logout);

        assertEquals(302, result.response().getStatus());

        assertEquals(
                "/login?logout",
                result.response().getRedirectedUrl()
        );

        Cookie cancelled = result.response().getCookie(COOKIE);

        assertNotNull(cancelled);
        assertEquals(0, cancelled.getMaxAge());

        assertNull(stored.get());

        verify(repository, times(1)).removeUserTokens(USER);

        verifyNoMoreInteractions(repository);
    }

    @Test
    void SEC17_realChainSharesRememberMeService() {

        List<Filter> filters = chain.getFilters();

        List<Filter> loginFilters = filters.stream()
                .filter(UsernamePasswordAuthenticationFilter.class::isInstance)
                .toList();

        List<Filter> rememberFilters = filters.stream()
                .filter(RememberMeAuthenticationFilter.class::isInstance)
                .toList();

        assertTrue(loginFilters.contains(loginFilter));
        assertEquals(1, loginFilters.size(),
                "Exactly one login filter is required");

        assertEquals(1, rememberFilters.size());

        for (Filter filter : loginFilters) {

            assertInstanceOf(
                    AbstractAuthenticationProcessingFilter.class,
                    filter
            );

            assertSame(
                    rememberMe,
                    ReflectionTestUtils.getField(
                            filter, "rememberMeServices"
                    )
            );
        }

        assertSame(
                rememberMe,
                ReflectionTestUtils.getField(
                        rememberFilters.get(0),
                        "rememberMeServices"
                )
        );

        System.out.println(
                "LOGIN_FILTER_COUNT=" + loginFilters.size()
        );

        System.out.println(
                "REMEMBER_ME_FILTER_COUNT=" + rememberFilters.size()
        );

        verifyNoInteractions(repository);
    }
}
