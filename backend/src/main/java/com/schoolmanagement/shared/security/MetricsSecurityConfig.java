package com.schoolmanagement.shared.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Prometheus scrape endpoint ({@code /actuator/prometheus}) with HTTP Basic credentials from METRICS_USERNAME /
 * METRICS_PASSWORD, the form Prometheus' {@code basic_auth} supports. Without a password the endpoint is closed.
 * This chain is checked before the main JWT chain and matches only that path; the account exists nowhere else.
 */
@Configuration(proxyBeanMethods = false)
public class MetricsSecurityConfig {

    static final String ROLE = "METRICS_SCRAPER";

    @Bean
    @Order(1)
    SecurityFilterChain metricsSecurityFilterChain(HttpSecurity http, PasswordEncoder encoder,
                                                   @Value("${app.metrics.username:prometheus}") String username,
                                                   @Value("${app.metrics.password:}") String password) throws Exception {
        http.securityMatcher("/actuator/prometheus")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
        if (password == null || password.isBlank()) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().denyAll());
            return http.build();
        }
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(new InMemoryUserDetailsManager(
                User.withUsername(username).password(encoder.encode(password)).roles(ROLE).build()));
        provider.setPasswordEncoder(encoder);
        http.authenticationManager(new ProviderManager(provider))
                .httpBasic(basic -> { })
                .authorizeHttpRequests(auth -> auth.anyRequest().hasRole(ROLE));
        return http.build();
    }
}
