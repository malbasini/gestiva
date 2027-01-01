package com.gestiva.config;

import com.gestiva.security.auth.CustomUserDetailsService;
import com.gestiva.security.auth.TenantUsernamePasswordAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;

import javax.sql.DataSource;
import java.util.Arrays;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;
    private final DataSource dataSource;

    public SecurityConfig(CustomUserDetailsService userDetailsService, DataSource dataSource) {
        this.userDetailsService = userDetailsService;
        this.dataSource = dataSource;
    }

    @Bean
    public TenantUsernamePasswordAuthenticationFilter tenantUsernamePasswordAuthenticationFilter(
            AuthenticationManager authenticationManager,
            org.springframework.security.web.authentication.RememberMeServices rememberMeServices
    ) {
        TenantUsernamePasswordAuthenticationFilter filter = new TenantUsernamePasswordAuthenticationFilter();
        filter.setAuthenticationManager(authenticationManager);
        filter.setRequiresAuthenticationRequestMatcher(
                new org.springframework.security.web.util.matcher.AntPathRequestMatcher("/login", "POST")
        );
        filter.setPasswordParameter("password");
        filter.setUsernameParameter("email");
        filter.setSecurityContextRepository(
                new org.springframework.security.web.context.HttpSessionSecurityContextRepository()
        );
        filter.setSessionAuthenticationStrategy(
                new org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy()
        );
        filter.setRememberMeServices(rememberMeServices);
        filter.setAuthenticationFailureHandler(
                new org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler("/login?error")
        );
        filter.setAuthenticationSuccessHandler(
                new org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler("/")
        );
        return filter;
    }
    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<
            TenantUsernamePasswordAuthenticationFilter>
            tenantLoginFilterServletRegistration(
                    TenantUsernamePasswordAuthenticationFilter filter
            ) {

        var registration =
                new org.springframework.boot.web.servlet
                        .FilterRegistrationBean<>(filter);

        registration.setEnabled(false);

        return registration;
    }

    // 🔑 Config della security
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            TenantUsernamePasswordAuthenticationFilter tenantUsernamePasswordAuthenticationFilter,
                                            AuthenticationProvider authenticationProvider,
            @org.springframework.beans.factory.annotation.Qualifier("rememberMeServices")
            org.springframework.security.web.authentication.RememberMeServices rememberMeServices) throws Exception {
        http
                .csrf(csrf -> csrf.ignoringRequestMatchers(
                        "/billing/paypal/webhook",
                        "/help/chat",
                        "/login"
                ))
                .authenticationProvider(authenticationProvider)
                .authorizeHttpRequests(auth -> auth

                        // pagine pubbliche vere
                        .requestMatchers(
                                "/",
                                "/products",
                                "/products/**",
                                "/pricing",
                                "/pricing/**",
                                "/contact",
                                "/contact/**",
                                "/login",
                                "/register",
                                "/images/**",
                                "/favicon.ico",
                                "/favicon.svg",
                                "/robots.txt",
                                "/sitemap.xml",
                                "/google*.html",
                                "/css/**",
                                "/js/**",
                                "/webjars/**",
                                "/error",
                                "/actuator/health",
                                "/actuator/info",
                                "/help/chat"
                        ).permitAll()

                        // dashboard
                        .requestMatchers("/dashboard/**")
                        .hasAnyRole("ADMIN", "SALES", "PURCHASING", "WAREHOUSE", "ACCOUNTING")

                        // settings
                        .requestMatchers("/settings/**").hasRole("ADMIN")
                        .requestMatchers("/admin/users/**").hasRole("ADMIN")
                        .requestMatchers("/admin/roles/**").hasRole("ADMIN")

                        // ciclo attivo
                        .requestMatchers("/customers/**").hasAnyRole("ADMIN", "SALES", "ACCOUNTING")
                        .requestMatchers("/quotes/**").hasAnyRole("ADMIN", "SALES")
                        .requestMatchers("/orders/**").hasAnyRole("ADMIN", "SALES")
                        .requestMatchers("/sales-orders/**").hasAnyRole("ADMIN", "SALES")
                        .requestMatchers("/delivery-notes/**").hasAnyRole("ADMIN", "SALES", "WAREHOUSE")

                        .requestMatchers("/invoices/**").hasAnyRole("ADMIN", "SALES", "ACCOUNTING")
                        .requestMatchers("/api/invoices/**").hasAnyRole("ADMIN", "SALES", "ACCOUNTING")


                        // GESTIVA V2 - PASSO 5.13.2395BG
                        // Customer Credit Notes (CCN).
                        //
                        // Tenant e company sono sempre ricavati
                        // dal contesto autenticato.
                        //
                        // Registrazione contabile:
                        // solo ADMIN e ACCOUNTING.

                        .requestMatchers(
                                org.springframework.http.HttpMethod.POST,
                                "/customer-credit-notes/{id}/register"
                        ).hasAnyRole("ADMIN", "ACCOUNTING")

                        // GESTIVA V2 - PASSO 5.13.2395LF
                        // Compensazioni note di credito clienti V11.
                        // Operazione riservata ad ADMIN e ACCOUNTING.
                        .requestMatchers(
                                org.springframework.http.HttpMethod.POST,
                                "/customer-credit-notes/{id}/compensations"
                        ).hasAnyRole("ADMIN", "ACCOUNTING")

                        // Creazione note clienti DRAFT,
                        // sia complete sia parziali.
                        .requestMatchers(
                                org.springframework.http.HttpMethod.POST,
                                "/customer-credit-notes",
                                "/customer-credit-notes/partial"
                        ).hasAnyRole(
                                "ADMIN", "SALES", "ACCOUNTING")

                        // Consultazione note clienti.
                        .requestMatchers(
                                org.springframework.http.HttpMethod.GET,
                                "/customer-credit-notes",
                                "/customer-credit-notes/**"
                        ).hasAnyRole(
                                "ADMIN", "SALES", "ACCOUNTING")

                        // Blocca eventuali altri metodi o
                        // operazioni CCN non esplicitamente previsti.
                        .requestMatchers(
                                "/customer-credit-notes",
                                "/customer-credit-notes/**"
                        ).denyAll()

                        // ciclo passivo
                        .requestMatchers("/suppliers/**").hasAnyRole("ADMIN", "PURCHASING", "ACCOUNTING")
                        .requestMatchers("/purchase-orders/**").hasAnyRole("ADMIN", "PURCHASING")
                        .requestMatchers(
                                org.springframework.http.HttpMethod.POST,
                                "/goods-receipts/{id}/invoice"
                        ).hasAnyRole("ADMIN", "PURCHASING")
                        // Futura creazione fattura parziale:
                        // POST riservato ad ADMIN e PURCHASING.
                        // Nessun endpoint applicativo attivato.
                        .requestMatchers(
                                org.springframework.http.HttpMethod.POST,
                                "/goods-receipts/{id}/invoice-partial"
                        ).hasAnyRole("ADMIN", "PURCHASING")
                        .requestMatchers("/goods-receipts/**").hasAnyRole("ADMIN", "PURCHASING", "WAREHOUSE")
                        .requestMatchers(
                                org.springframework.http.HttpMethod.POST,
                                "/supplier-invoices/{id}/register"
                        ).hasAnyRole("ADMIN", "ACCOUNTING")
                        .requestMatchers("/supplier-invoices/**").hasAnyRole("ADMIN", "PURCHASING", "ACCOUNTING")


                        // GESTIVA V2 - PASSO 5.13.2392S
                        // Compensazioni V10:
                        // operazione riservata ad ADMIN e ACCOUNTING.
                        .requestMatchers(
                                org.springframework.http.HttpMethod.POST,
                                "/supplier-credit-notes/{id}/compensations"
                        ).hasAnyRole("ADMIN", "ACCOUNTING")

                        // Gestiva V2 — SCN: autorizzazioni HTTP.
                        // Nessun controller SCN attivato in questa fase.
                        .requestMatchers(
                                org.springframework.http.HttpMethod.POST,
                                "/supplier-credit-notes/{id}/register"
                        ).hasAnyRole("ADMIN", "ACCOUNTING")
                        .requestMatchers(
                                org.springframework.http.HttpMethod.POST,
                                "/supplier-credit-notes"
                        ).hasAnyRole("ADMIN", "PURCHASING", "ACCOUNTING")
                        .requestMatchers(
                                "/supplier-credit-notes",
                                "/supplier-credit-notes/**"
                        ).hasAnyRole("ADMIN", "PURCHASING", "ACCOUNTING")

                        // magazzino
                        .requestMatchers("/warehouse/warehouses", "/warehouse/warehouses/**").hasAnyRole("ADMIN", "WAREHOUSE")
                        .requestMatchers("/warehouse/locations", "/warehouse/locations/**").hasAnyRole("ADMIN", "WAREHOUSE")
                        .requestMatchers("/warehouse/uoms/**").hasAnyRole("ADMIN", "WAREHOUSE")
                        .requestMatchers("/items/*/uoms", "/items/*/uoms/**").hasAnyRole("ADMIN", "WAREHOUSE")
                        .requestMatchers("/items/**").hasAnyRole("ADMIN", "SALES", "PURCHASING", "WAREHOUSE", "ACCOUNTING")
                        .requestMatchers("/inventory/**").hasAnyRole("ADMIN", "WAREHOUSE")
                        .requestMatchers("/inventory-adjustments/**").hasAnyRole("ADMIN", "WAREHOUSE")
                        .requestMatchers("/inventory-movements/**").hasAnyRole("ADMIN", "WAREHOUSE")
                        .requestMatchers("/inventory-valuations/**").hasAnyRole("ADMIN", "WAREHOUSE", "ACCOUNTING")
                        .requestMatchers("/tenant-settings/inventory-valuation/**").hasAnyRole("ADMIN", "WAREHOUSE")

                        // contabilità
                        .requestMatchers("/payments/**").hasAnyRole("ADMIN", "ACCOUNTING")
                        .requestMatchers("/payment-dues/**").hasAnyRole("ADMIN", "ACCOUNTING")
                        .requestMatchers("/accounting-entries/**").hasAnyRole("ADMIN", "ACCOUNTING")
                        .requestMatchers("/accounting-dashboard/**").hasAnyRole("ADMIN", "ACCOUNTING")
                        .requestMatchers("/v2/accounts/**").hasAnyRole("ADMIN", "ACCOUNTING")
                        .requestMatchers("/v2/journal-entries/**").hasAnyRole("ADMIN", "ACCOUNTING")
                        .requestMatchers("/accounting/**").hasAnyRole("ADMIN", "ACCOUNTING")
                        .requestMatchers("/vat-registers/**").hasAnyRole("ADMIN", "ACCOUNTING")

                        .requestMatchers("/403").authenticated()

                        .anyRequest().authenticated()
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(org.springframework.security.config.http.SessionCreationPolicy.IF_REQUIRED)
                )
                .exceptionHandling(exceptions -> exceptions
                        .accessDeniedHandler(new GestivaAccessDeniedHandler())
                        .authenticationEntryPoint(
                                new org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint("/login")
                        )
                )
                .formLogin(AbstractHttpConfigurer::disable)
                .rememberMe(rememberMe -> rememberMe
                        .rememberMeServices(rememberMeServices)
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                );

        http.addFilterAt(
                tenantUsernamePasswordAuthenticationFilter,
                org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class
        );

        return http.build();
    }
    // 🔑 Provider che usa il tuo CustomUserDetailsService
    @Bean
    public DaoAuthenticationProvider authProvider(PasswordEncoder encoder) {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(encoder);
        return authProvider;
    }

    // 🔑 AuthenticationManager da esporre al contesto
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PersistentTokenRepository persistentTokenRepository(DataSource dataSource) {
        JdbcTokenRepositoryImpl repo = new JdbcTokenRepositoryImpl();
        repo.setDataSource(dataSource);
        repo.setCreateTableOnStartup(false);
        return repo;
    }
    @Bean
    public HttpFirewall allowPropfindHttpFirewall() {
        StrictHttpFirewall firewall = new StrictHttpFirewall();
        // Aggiungiamo PROPFIND alla lista dei metodi consentiti
        firewall.setAllowedHttpMethods(Arrays.asList(
                "GET", "POST", "PUT", "DELETE", "PATCH", "HEAD", "OPTIONS", "PROPFIND"
        ));
        return firewall;
    }

    @Bean
    public org.springframework.security.web.authentication.RememberMeServices rememberMeServices(
            com.gestiva.security.auth.CustomUserDetailsService customUserDetailsService,
            org.springframework.security.web.authentication.rememberme.PersistentTokenRepository persistentTokenRepository,
            @org.springframework.beans.factory.annotation.Value("${gestiva.security.remember-me.key}")
            String rememberMeKey
    ) {
        if (rememberMeKey == null || rememberMeKey.isBlank() || rememberMeKey.length() < 32) {
            throw new IllegalArgumentException("Remember-me key must contain at least 32 characters");
        }

        var services = new org.springframework.security.web.authentication.rememberme.PersistentTokenBasedRememberMeServices(
                rememberMeKey,
                customUserDetailsService,
                persistentTokenRepository
        );
        services.setParameter("rememberMe");
        services.setAlwaysRemember(false);
        services.setTokenValiditySeconds(2 * 24 * 60 * 60);
        return services;
    }

}