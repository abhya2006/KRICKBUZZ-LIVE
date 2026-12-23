package com.krickbuzz.live.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtTokenService tokens;
    @Value("${app.observability.enabled:false}") private boolean observabilityEnabled;
    @Value("${app.observability.token:}") private String observabilityToken;
    public JwtAuthenticationFilter(JwtTokenService tokens) { this.tokens = tokens; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if ("/actuator/prometheus".equals(request.getRequestURI())) {
            boolean authorized = observabilityEnabled && hasValidMetricsToken(authorization);
            if (!authorized) {
                SecurityContextHolder.clearContext();
                response.setStatus(observabilityEnabled ? HttpServletResponse.SC_UNAUTHORIZED : HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            var metrics = new UsernamePasswordAuthenticationToken("prometheus", null,
                    List.of(new SimpleGrantedAuthority("ROLE_METRICS")));
            SecurityContextHolder.getContext().setAuthentication(metrics);
            chain.doFilter(request, response);
            return;
        }
        if (authorization != null && authorization.startsWith("Bearer ")) {
            try {
                AuthPrincipal user = tokens.verify(authorization.substring(7).trim());
                var auth = new UsernamePasswordAuthenticationToken(user, null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
                SecurityContextHolder.getContext().setAuthentication(auth);
            } catch (IllegalArgumentException ignored) { SecurityContextHolder.clearContext(); }
        }
        chain.doFilter(request, response);
    }

    private boolean hasValidMetricsToken(String authorization) {
        if (authorization == null || observabilityToken == null || observabilityToken.isBlank()) return false;
        byte[] supplied = authorization.getBytes(StandardCharsets.UTF_8);
        byte[] expected = ("Bearer " + observabilityToken).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(supplied, expected);
    }
}
