
package com.gestiva.config;

import com.gestiva.security.auth.CustomUserDetailsService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.rememberme.PersistentRememberMeToken;
import org.springframework.security.web.authentication.rememberme.PersistentTokenBasedRememberMeServices;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SecurityRememberMeCharacterizationTest {

    private static final String TEST_KEY =
            "synthetic-only-key-for-tests-00000001";

    private static final String USER =
            "synthetic-remember-me-user";

    private static final String SERIES =
            "synthetic-series";

    private static final String TOKEN =
            "synthetic-token";

    private PersistentTokenRepository repository;
    private CustomUserDetailsService users;
    private PersistentTokenBasedRememberMeServices services;
    private UserDetails user;
    private Authentication authentication;

    @BeforeEach
    void prepare() {
        repository = mock(PersistentTokenRepository.class);
        users = mock(CustomUserDetailsService.class);

        SecurityConfig configuration =
                new SecurityConfig(
                        users,
                        mock(DataSource.class)
                );

        services = (PersistentTokenBasedRememberMeServices)
                configuration.rememberMeServices(
                        users,
                        repository,
                        TEST_KEY
                );

        user = User.withUsername(USER)
                .password("{noop}synthetic-only")
                .roles("USER")
                .build();

        authentication =
                new UsernamePasswordAuthenticationToken(
                        user,
                        "synthetic-only",
                        user.getAuthorities()
                );
    }

    private MockHttpServletRequest loginRequest() {
        return new MockHttpServletRequest(
                "POST",
                "/login"
        );
    }

    private MockHttpServletRequest rememberedRequest() {
        var request =
                new MockHttpServletRequest("GET", "/");

        String encoded = Base64.getEncoder()
                .encodeToString(
                        (SERIES + ":" + TOKEN)
                                .getBytes(
                                    StandardCharsets.UTF_8
                                )
                );

        request.setCookies(
                new Cookie("remember-me", encoded)
        );

        return request;
    }

    @Test
    void SEC01_loginWithoutRememberMeCreatesNoToken() {
        var response = new MockHttpServletResponse();

        services.loginSuccess(
                loginRequest(),
                response,
                authentication
        );

        verifyNoInteractions(repository);
        assertNull(response.getCookie("remember-me"));
    }

    @Test
    void SEC02_explicitFalseCreatesNoToken() {
        var request = loginRequest();
        request.setParameter("rememberMe", "false");

        var response = new MockHttpServletResponse();

        services.loginSuccess(
                request,
                response,
                authentication
        );

        verifyNoInteractions(repository);
        assertNull(response.getCookie("remember-me"));
    }

    @Test
    void SEC03_selectedRememberMeCreatesOneToken() {
        var request = loginRequest();
        request.setParameter("rememberMe", "on");

        var response = new MockHttpServletResponse();

        services.loginSuccess(
                request,
                response,
                authentication
        );

        verify(repository, times(1))
                .createNewToken(
                        any(PersistentRememberMeToken.class)
                );

        Cookie cookie = response.getCookie("remember-me");

        assertNotNull(cookie);

        // Consolidated policy: 48 hours.
        assertEquals(2 * 24 * 60 * 60, cookie.getMaxAge());
    }

    @Test
    void SEC04_validPersistentCookieRotatesToken() {
        when(repository.getTokenForSeries(SERIES))
                .thenReturn(
                        new PersistentRememberMeToken(
                                USER, SERIES, TOKEN, new Date()
                        )
                );

        when(users.loadUserByUsername(USER))
                .thenReturn(user);

        var response = new MockHttpServletResponse();

        Authentication result = services.autoLogin(
                rememberedRequest(),
                response
        );

        assertNotNull(result);
        assertEquals(USER, result.getName());

        verify(repository, times(1))
                .updateToken(
                        eq(SERIES),
                        anyString(),
                        any(Date.class)
                );

        verify(repository, never())
                .createNewToken(any());

        assertNotNull(
                response.getCookie("remember-me")
        );
    }

    @Test
    void SEC05_expiredCookieIsRejected() {
        Date expired = new Date(
                System.currentTimeMillis()
                        - 4L * 24 * 60 * 60 * 1000
        );

        when(repository.getTokenForSeries(SERIES))
                .thenReturn(
                        new PersistentRememberMeToken(
                                USER, SERIES, TOKEN, expired
                        )
                );

        Authentication result = services.autoLogin(
                rememberedRequest(),
                new MockHttpServletResponse()
        );

        assertNull(result);

        verify(repository, never())
                .updateToken(
                        anyString(),
                        anyString(),
                        any(Date.class)
                );

        verify(repository, never())
                .createNewToken(any());
    }

    @Test
    void SEC06_logoutRequestsTokenRevocation() {
        services.logout(
                new MockHttpServletRequest("POST", "/logout"),
                new MockHttpServletResponse(),
                authentication
        );

        verify(repository, times(1))
                .removeUserTokens(USER);
    }


    @Test
    void SEC07_cookieOlderThan48HoursIsRejected() {
        Date expired = new Date(
                System.currentTimeMillis()
                        - 49L * 60 * 60 * 1000
        );

        when(repository.getTokenForSeries(SERIES))
                .thenReturn(
                        new PersistentRememberMeToken(
                                USER, SERIES, TOKEN, expired
                        )
                );

        Authentication result = services.autoLogin(
                rememberedRequest(),
                new MockHttpServletResponse()
        );

        assertNull(result);

        verify(repository, never())
                .updateToken(
                        anyString(),
                        anyString(),
                        any(Date.class)
                );
    }

    @Test
    void SEC08_cookieYoungerThan48HoursIsAccepted() {
        Date valid = new Date(
                System.currentTimeMillis()
                        - 47L * 60 * 60 * 1000
        );

        when(repository.getTokenForSeries(SERIES))
                .thenReturn(
                        new PersistentRememberMeToken(
                                USER, SERIES, TOKEN, valid
                        )
                );

        when(users.loadUserByUsername(USER))
                .thenReturn(user);

        Authentication result = services.autoLogin(
                rememberedRequest(),
                new MockHttpServletResponse()
        );

        assertNotNull(result);
        assertEquals(USER, result.getName());

        verify(repository, times(1))
                .updateToken(
                        eq(SERIES),
                        anyString(),
                        any(Date.class)
                );
    }

    @Test
    void SEC09_missingBlankOrShortKeysAreRejected() {
        SecurityConfig configuration =
                new SecurityConfig(
                        users,
                        mock(DataSource.class)
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> configuration.rememberMeServices(
                        users, repository, null
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> configuration.rememberMeServices(
                        users, repository, " "
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> configuration.rememberMeServices(
                        users, repository, "short"
                )
        );

        verifyNoInteractions(repository);
    }

    @Test
    void SEC10_configuredKeyMatchesAuthenticationProvider() {
        when(repository.getTokenForSeries(SERIES))
                .thenReturn(
                        new PersistentRememberMeToken(
                                USER, SERIES, TOKEN, new Date()
                        )
                );

        when(users.loadUserByUsername(USER))
                .thenReturn(user);

        Authentication result = services.autoLogin(
                rememberedRequest(),
                new MockHttpServletResponse()
        );

        assertNotNull(result);

        var provider =
                new org.springframework.security.authentication
                        .RememberMeAuthenticationProvider(TEST_KEY);

        assertNotNull(provider.authenticate(result));

        var differentProvider =
                new org.springframework.security.authentication
                        .RememberMeAuthenticationProvider(
                                "different-synthetic-key-00000001"
                        );

        assertThrows(
                org.springframework.security.authentication
                        .BadCredentialsException.class,
                () -> differentProvider.authenticate(result)
        );
    }

}
