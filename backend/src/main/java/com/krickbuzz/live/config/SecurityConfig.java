package com.krickbuzz.live.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.auth.JwtAuthenticationFilter;
import com.krickbuzz.live.auth.GoogleOAuthSuccessHandler;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

@Configuration
public class SecurityConfig {
    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwt, ObjectMapper json,
                                            ObjectProvider<ClientRegistrationRepository> registrations,
                                            GoogleOAuthSuccessHandler googleSuccess) throws Exception {
        http
                // Authentication uses explicit bearer headers; cookies are not used by this API.
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .headers(headers -> {
                    headers.contentTypeOptions(Customizer.withDefaults());
                    headers.frameOptions(frame -> frame.deny());
                    headers.referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER));
                    headers.permissionsPolicy(permissions -> permissions.policy("camera=(), microphone=(), geolocation=()"));
                    headers.contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'; base-uri 'none'"));
                    headers.httpStrictTransportSecurity(hsts -> hsts.maxAgeInSeconds(31_536_000).includeSubDomains(true));
                })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/api/ai/status").permitAll()
                        .requestMatchers("/api/health", "/api/auth/signup", "/api/auth/login", "/api/matches/*/ask", "/api/matches/*/win-probability", "/ws/**", "/", "/assets/**", "/live.*", "/match-centre", "/matches/**", "/login", "/signup", "/oauth2/**", "/login/oauth2/**").permitAll()
                        .requestMatchers("/api/auth/me").authenticated()
                        .requestMatchers("/api/admin/**", "/api/matches/*/simulate").hasRole("ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/api/**").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, ex) -> writeError(response, json, 401, "Authentication required."))
                        .accessDeniedHandler((request, response, ex) -> writeError(response, json, 403, "You do not have permission to do that.")))
                .addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class);
        if (registrations.getIfAvailable() != null) {
            http.oauth2Login(oauth -> oauth.successHandler(googleSuccess)
                    .failureHandler((request, response, exception) -> {
                        String errorCode = exception instanceof OAuth2AuthenticationException oauthError
                                ? oauthError.getError().getErrorCode()
                                : exception.getClass().getSimpleName();
                        log.warn("Google OAuth login failed (code={})", errorCode.replaceAll("[^A-Za-z0-9_.-]", "_"));
                        response.sendRedirect(googleSuccess.failureRedirect());
                    }));
        }
        return http.build();
    }

    private void writeError(HttpServletResponse response, ObjectMapper json, int status, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), Map.of("message", message));
    }
}

