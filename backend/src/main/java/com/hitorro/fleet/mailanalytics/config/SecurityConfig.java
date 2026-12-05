/*
 * Copyright (c) 2006-2026 Chris Collins
 */
package com.hitorro.fleet.mailanalytics.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * HITORRO-23: the mailbox API requires a bearer token
 * ({@code mailanalytics.security.api-token}). Fail closed: if no token is
 * configured, all {@code /api/**} requests are refused (nothing is generated or
 * logged). Static SPA assets and {@code /actuator/health} stay public.
 */
@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, MailAnalyticsProperties props) throws Exception {
        String configured = props.getSecurity().getApiToken();
        String token = configured == null ? "" : configured.trim();
        byte[] expected = null; // null = fail closed: no request can authenticate
        if (token.isEmpty()) {
            log.warn("mailanalytics.security.api-token (MAILANALYTICS_API_TOKEN) is not set: "
                    + "every /api/** request will be refused with 401 until a token is configured");
        } else {
            expected = token.getBytes(StandardCharsets.UTF_8);
        }

        http
                .csrf(AbstractHttpConfigurer::disable) // stateless bearer auth, no cookies
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(Customizer.withDefaults()) // uses CorsConfig's MVC mappings
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.OPTIONS, "/api/**").permitAll() // preflight; CORS policy decides
                        .requestMatchers("/api/**").authenticated()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/actuator/**").authenticated()
                        .anyRequest().permitAll()) // SPA shell and static assets only
                .addFilterBefore(new BearerTokenFilter(expected), BasicAuthenticationFilter.class);
        return http.build();
    }

    static final class BearerTokenFilter extends OncePerRequestFilter {
        private final byte[] expected;

        /** @param expected the token bytes, or null to refuse everything */
        BearerTokenFilter(byte[] expected) { this.expected = expected; }

        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            String h = req.getHeader("Authorization");
            if (expected != null && h != null && h.regionMatches(true, 0, "Bearer ", 0, 7)) {
                byte[] given = h.substring(7).trim().getBytes(StandardCharsets.UTF_8);
                if (MessageDigest.isEqual(given, expected)) {
                    SecurityContextHolder.getContext().setAuthentication(
                            UsernamePasswordAuthenticationToken.authenticated(
                                    "api-client", null, AuthorityUtils.createAuthorityList("ROLE_API")));
                }
            }
            chain.doFilter(req, res);
        }
    }
}
