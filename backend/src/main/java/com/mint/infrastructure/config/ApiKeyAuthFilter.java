package com.mint.infrastructure.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * A minimal, demo-appropriate authentication control: every {@code
 * /api/v1/**} request must carry the configured {@code X-API-Key} header.
 * This is explicitly not a real identity system — no per-user principals,
 * no OAuth, no session or token expiry — see SECURITY.md for what a
 * production system would need instead. Its point is to demonstrate that
 * MINT's endpoints aren't wide open, and that the secret is supplied via
 * environment configuration ({@code mint.security.api-key}) rather than
 * hardcoded, per SECURITY.md's "secrets via environment variables" rule.
 *
 * <p>If no key is configured (local development, {@code
 * mint.security.api-key} unset) the filter allows every request through —
 * an explicit, documented choice so a fresh checkout runs without extra
 * setup, not an accidental bypass.
 */
@Component
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    private static final String HEADER = "X-API-Key";

    @Value("${mint.security.api-key:}")
    private String configuredApiKey;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/v1/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (configuredApiKey == null || configuredApiKey.isBlank()) {
            chain.doFilter(request, response);
            return;
        }
        String provided = request.getHeader(HEADER);
        if (!configuredApiKey.equals(provided)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"Missing or invalid " + HEADER + " header\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
