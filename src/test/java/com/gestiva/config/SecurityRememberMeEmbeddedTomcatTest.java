package com.gestiva.config;

import com.gestiva.security.auth.CustomUserDetailsService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityFilterAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.DispatcherServletAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.servlet.context.AnnotationConfigServletWebServerApplicationContext;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.MapPropertySource;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentRememberMeToken;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;

import javax.sql.DataSource;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SecurityRememberMeEmbeddedTomcatTest {

    private static final String TENANT = "synthetic-tenant";

    private static final String EMAIL =
            "synthetic@example.invalid";

    private static final String USER = TENANT + "|" + EMAIL;

    private static final String PASSWORD = "synthetic-only";

    private static final String KEY =
            "synthetic-embedded-key-for-tests-0001";

    private static final String PAGE =
            "/accounting/remember-me-certification";

    @TempDir
    Path temporaryDirectory;

    static final class State {

        final AtomicReference<PersistentRememberMeToken> token =
                new AtomicReference<>();
    }

    @Configuration(proxyBeanMethods = false)
    @Import(SecurityConfig.class)
    @ImportAutoConfiguration({
            DispatcherServletAutoConfiguration.class,
            WebMvcAutoConfiguration.class,
            SecurityFilterAutoConfiguration.class
    })
    static class IsolatedConfiguration {

        @Bean
        TomcatServletWebServerFactory servletWebServerFactory(
                @Value("${certification.tomcat.base}") String base
        ) throws Exception {

            TomcatServletWebServerFactory factory =
                    new TomcatServletWebServerFactory(0);

            factory.setAddress(
                    InetAddress.getByName("127.0.0.1")
            );

            factory.setBaseDirectory(
                    Path.of(base).toFile()
            );

            return factory;
        }

        @Bean
        DataSource dataSource() {

            return mock(DataSource.class);
        }

        @Bean
        CustomUserDetailsService customUserDetailsService() {

            CustomUserDetailsService users =
                    mock(CustomUserDetailsService.class);

            when(users.loadUserByUsername(USER))
                    .thenAnswer(invocation ->
                            User.withUsername(USER)
                                    .password("{noop}" + PASSWORD)
                                    .roles("ACCOUNTING")
                                    .build()
                    );

            return users;
        }

        @Bean
        PasswordEncoder passwordEncoder() {

            return PasswordEncoderFactories
                    .createDelegatingPasswordEncoder();
        }

        @Bean
        State state() {
            return new State();
        }

        @Bean
        @Primary
        PersistentTokenRepository syntheticTokenRepository(
                State state
        ) {

            PersistentTokenRepository repository =
                    mock(PersistentTokenRepository.class);

            doAnswer(invocation -> {

                assertNull(
                        state.token.get(),
                        "Unexpected duplicate token"
                );

                state.token.set(invocation.getArgument(0));

                return null;

            }).when(repository).createNewToken(
                    any(PersistentRememberMeToken.class)
            );

            when(repository.getTokenForSeries(anyString()))
                    .thenAnswer(invocation -> {

                        var token = state.token.get();

                        return token != null
                                && token.getSeries().equals(
                                        invocation.getArgument(0)
                                ) ? token : null;
                    });

            doAnswer(invocation -> {

                var current = state.token.get();

                assertNotNull(current);

                assertEquals(
                        current.getSeries(),
                        invocation.getArgument(0)
                );

                state.token.set(
                        new PersistentRememberMeToken(
                                current.getUsername(),
                                invocation.getArgument(0),
                                invocation.getArgument(1),
                                invocation.getArgument(2)
                        )
                );

                return null;

            }).when(repository).updateToken(
                    anyString(),
                    anyString(),
                    any(Date.class)
            );

            doAnswer(invocation -> {

                assertEquals(USER, invocation.getArgument(0));

                state.token.set(null);

                return null;

            }).when(repository).removeUserTokens(anyString());

            return repository;
        }

        @Bean
        ProbeController probeController() {
            return new ProbeController();
        }
    }

    @RestController
    static class ProbeController {

        @GetMapping(PAGE)
        String probe(HttpServletRequest request) {

            Authentication authentication =
                    SecurityContextHolder.getContext()
                            .getAuthentication();

            CsrfToken csrf = (CsrfToken) request.getAttribute(
                    CsrfToken.class.getName()
            );

            if (authentication == null || csrf == null) {
                throw new IllegalStateException(
                        "Missing authentication or CSRF token"
                );
            }

            return authentication.getName() + "\n"
                    + authentication.getClass().getSimpleName() + "\n"
                    + csrf.getParameterName() + "\n"
                    + csrf.getToken();
        }
    }

    private HttpResponse<String> send(
            HttpClient client,
            URI base,
            String method,
            String path,
            String body,
            String cookie
    ) throws Exception {

        HttpRequest.Builder request =
                HttpRequest.newBuilder(base.resolve(path))
                        .timeout(Duration.ofSeconds(15));

        if (cookie != null && !cookie.isBlank()) {
            request.header("Cookie", cookie);
        }

        if ("POST".equals(method)) {

            request.header(
                    "Content-Type",
                    "application/x-www-form-urlencoded"
            );

            request.POST(
                    HttpRequest.BodyPublishers.ofString(body)
            );

        } else {
            request.GET();
        }

        return client.send(
                request.build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private HttpResponse<String> login(
            HttpClient client,
            URI base,
            boolean remember
    ) throws Exception {

        String body =
                "tenantSlug=" + TENANT
                + "&email=synthetic%40example.invalid"
                + "&password=" + PASSWORD;

        if (remember) {
            body += "&rememberMe=on";
        }

        var response = send(
                client, base, "POST", "/login", body, null
        );

        assertEquals(302, response.statusCode());

        String location = response.headers()
                .firstValue("Location")
                .orElseThrow();

        assertEquals("/", base.resolve(location).getPath());

        return response;
    }

    private String cookie(
            HttpResponse<String> response,
            String name
    ) {

        return response.headers()
                .allValues("Set-Cookie")
                .stream()
                .map(value -> value.split(";", 2)[0])
                .filter(value -> value.startsWith(name + "="))
                .findFirst()
                .orElse(null);
    }

    private String requiredCookie(
            HttpResponse<String> response,
            String name
    ) {

        String value = cookie(response, name);

        assertNotNull(value, "Missing expected cookie: " + name);

        return value;
    }

    private void assertAuthenticated(
            HttpResponse<String> response
    ) {

        assertEquals(200, response.statusCode());

        assertEquals(
                USER,
                response.body().split("\n", -1)[0]
        );
    }

    @Test
    void embeddedBootRememberMeLifecycle() throws Exception {

        Map<String, Object> properties = new HashMap<>();

        properties.put(
                "gestiva.security.remember-me.key",
                KEY
        );

        properties.put(
                "certification.tomcat.base",
                temporaryDirectory.toString()
        );

        properties.put("spring.flyway.enabled", "false");
        properties.put("spring.sql.init.mode", "never");
        properties.put("spring.jpa.hibernate.ddl-auto", "none");
        properties.put("server.address", "127.0.0.1");
        properties.put("server.port", "0");

        try (var context =
                     new AnnotationConfigServletWebServerApplicationContext()) {

            context.getEnvironment().getPropertySources()
                    .addFirst(
                            new MapPropertySource(
                                    "isolated-certification",
                                    properties
                            )
                    );

            context.register(IsolatedConfiguration.class);

            context.refresh();

            int port = context.getWebServer().getPort();

            assertTrue(port > 0);
            assertNotEquals(8080, port);

            URI base = URI.create(
                    "http://127.0.0.1:" + port
            );

            DataSource dataSource =
                    context.getBean(DataSource.class);

            State state = context.getBean(State.class);

            PersistentTokenRepository repository =
                    context.getBean(
                            "syntheticTokenRepository",
                            PersistentTokenRepository.class
                    );

            try (HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .connectTimeout(Duration.ofSeconds(5))
                    .build()) {

                // SEC19: actual servlet filter registration.

                var registrations = context.getServletContext()
                        .getFilterRegistrations();

                assertTrue(
                        registrations.containsKey(
                                "springSecurityFilterChain"
                        )
                );

                System.out.println(
                        "SERVLET_FILTER_REGISTRATION_NAMES="
                                + registrations.keySet()
                );

                System.out.println(
                        "CUSTOM_LOGIN_FILTER_SERVLET_REGISTERED="
                                + registrations.containsKey(
                                    "tenantUsernamePasswordAuthenticationFilter"
                                )
                );

                assertFalse(
                        registrations.containsKey(
                                "tenantUsernamePasswordAuthenticationFilter"
                        ),
                        "Custom login filter must not be a servlet filter"
                );

                assertFalse(
                        registrations.values().stream()
                                .anyMatch(registration ->
                                        com.gestiva.security.auth
                                                .TenantUsernamePasswordAuthenticationFilter
                                                .class.getName()
                                                .equals(registration.getClassName())
                                ),
                        "Unexpected direct servlet login filter registration"
                );

                System.out.println("SEC19=PASS");

                // SEC26: failed login must never create a token.

                var failedLogin = send(
                        client,
                        base,
                        "POST",
                        "/login",
                        "tenantSlug=" + TENANT
                                + "&email=synthetic%40example.invalid"
                                + "&password=invalid-synthetic-password"
                                + "&rememberMe=on",
                        null
                );

                assertEquals(302, failedLogin.statusCode());

                assertTrue(
                        failedLogin.headers()
                                .firstValue("Location")
                                .orElseThrow()
                                .endsWith("/login?error")
                );

                assertNull(state.token.get());

                verifyNoInteractions(repository);

                System.out.println(
                        "FAILED_LOGIN_TOKEN_CREATION=NONE"
                );

                System.out.println("SEC26=PASS");

                // SEC20: normal login without persistent token.

                var ordinary = login(client, base, false);

                assertNull(cookie(ordinary, "remember-me"));

                String ordinarySession =
                        requiredCookie(ordinary, "JSESSIONID");

                var ordinaryPage = send(
                        client, base,
                        "GET", PAGE, null, ordinarySession
                );

                assertAuthenticated(ordinaryPage);

                verifyNoInteractions(repository);

                System.out.println("SEC20=PASS");

                // SEC21: selected remember-me creates one token.

                var remembered = login(client, base, true);

                String session =
                        requiredCookie(remembered, "JSESSIONID");

                String rememberCookie =
                        requiredCookie(remembered, "remember-me");

                var original = state.token.get();

                assertNotNull(original);

                assertEquals(USER, original.getUsername());

                verify(repository, times(1))
                        .createNewToken(
                                any(PersistentRememberMeToken.class)
                        );

                verifyNoMoreInteractions(repository);

                System.out.println("SEC21=PASS");

                // SEC22: existing session must not rotate token.

                clearInvocations(repository);

                var active = send(
                        client, base,
                        "GET", PAGE, null,
                        session + "; " + rememberCookie
                );

                assertAuthenticated(active);

                assertTrue(
                        active.body().contains(
                                "UsernamePasswordAuthenticationToken"
                        )
                );

                assertSame(original, state.token.get());

                verifyNoInteractions(repository);

                System.out.println("SEC22=PASS");

                // SEC23: cookie alone authenticates and rotates.

                var newSession = send(
                        client, base,
                        "GET", PAGE, null, rememberCookie
                );

                assertAuthenticated(newSession);

                assertTrue(
                        newSession.body().contains(
                                "RememberMeAuthenticationToken"
                        )
                );

                String renewed = requiredCookie(
                        newSession, "remember-me"
                );

                assertNotEquals(rememberCookie, renewed);

                assertEquals(
                        original.getSeries(),
                        state.token.get().getSeries()
                );

                assertEquals(USER, state.token.get().getUsername());

                assertNotEquals(
                        original.getTokenValue(),
                        state.token.get().getTokenValue()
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

                System.out.println("SEC23=PASS");

                // SEC24: real HTTP logout using CSRF.

                clearInvocations(repository);

                String[] csrf = active.body().split("\n", -1);

                assertEquals(4, csrf.length);

                String logoutBody =
                        java.net.URLEncoder.encode(
                                csrf[2],
                                java.nio.charset.StandardCharsets.UTF_8
                        )
                        + "="
                        + java.net.URLEncoder.encode(
                                csrf[3],
                                java.nio.charset.StandardCharsets.UTF_8
                        );

                var logout = send(
                        client, base,
                        "POST", "/logout",
                        logoutBody,
                        session + "; " + renewed
                );

                assertEquals(302, logout.statusCode());

                assertTrue(
                        logout.headers()
                                .firstValue("Location")
                                .orElseThrow()
                                .endsWith("/login?logout")
                );

                assertNull(state.token.get());

                verify(repository, times(1))
                        .removeUserTokens(USER);

                verifyNoMoreInteractions(repository);

                System.out.println("SEC24=PASS");

                // SEC25: expired cookie cannot open protected page.

                clearInvocations(repository);

                var expiring = login(client, base, true);

                String expiredCookie =
                        requiredCookie(expiring, "remember-me");

                var token = state.token.get();

                assertNotNull(token);

                state.token.set(
                        new PersistentRememberMeToken(
                                token.getUsername(),
                                token.getSeries(),
                                token.getTokenValue(),
                                new Date(
                                        System.currentTimeMillis()
                                        - 49L * 60 * 60 * 1000
                                )
                        )
                );

                clearInvocations(repository);

                var denied = send(
                        client, base,
                        "GET", PAGE, null, expiredCookie
                );

                assertEquals(302, denied.statusCode());

                assertTrue(
                        denied.headers()
                                .firstValue("Location")
                                .orElseThrow()
                                .endsWith("/login")
                );

                verify(repository, never())
                        .updateToken(
                                anyString(),
                                anyString(),
                                any(Date.class)
                        );

                verify(repository, never())
                        .createNewToken(any());

                System.out.println("SEC25=PASS");

            } finally {

                verifyNoInteractions(dataSource);
            }
        }

        System.out.println("ISOLATED_BOOT_CONTEXT_CLOSED=PASS");
    }
}
