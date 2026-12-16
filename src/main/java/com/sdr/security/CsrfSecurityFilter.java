package com.sdr.security;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * Session-bound synchronizer token protection for state-changing requests,
 * together with baseline browser security headers.
 */
public class CsrfSecurityFilter implements Filter {

    private static final String SESSION_TOKEN_KEY =
            CsrfSecurityFilter.class.getName() + ".TOKEN";
    private static final String REQUEST_TOKEN_ATTRIBUTE = "_csrf";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public void init(FilterConfig filterConfig) {
        // No external resources to initialize.
    }

    @Override
    public void doFilter(
            ServletRequest servletRequest,
            ServletResponse servletResponse,
            FilterChain chain) throws IOException, ServletException {

        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;

        addSecurityHeaders(request, response);

        HttpSession session = request.getSession(true);
        String token = (String) session.getAttribute(SESSION_TOKEN_KEY);
        if (token == null) {
            byte[] randomBytes = new byte[32];
            RANDOM.nextBytes(randomBytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
            session.setAttribute(SESSION_TOKEN_KEY, token);
        }
        request.setAttribute(REQUEST_TOKEN_ATTRIBUTE, token);

        String method = request.getMethod();
        if (isStateChangingMethod(method)) {
            String submittedToken = request.getHeader("X-CSRF-Token");
            if (submittedToken == null || submittedToken.isEmpty()) {
                // Servlet multipart-config enables container parsing of this field.
                submittedToken = request.getParameter(REQUEST_TOKEN_ATTRIBUTE);
            }

            if (!constantTimeEquals(token, submittedToken)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing CSRF token.");
                return;
            }
        }

        chain.doFilter(request, response);
    }

    private boolean isStateChangingMethod(String method) {
        return "POST".equalsIgnoreCase(method)
                || "PUT".equalsIgnoreCase(method)
                || "PATCH".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method);
    }

    private boolean constantTimeEquals(String expected, String provided) {
        if (expected == null || provided == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                provided.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private void addSecurityHeaders(
            HttpServletRequest request,
            HttpServletResponse response) {

        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        response.setHeader("X-Permitted-Cross-Domain-Policies", "none");
        response.setHeader("Content-Security-Policy",
                "base-uri 'self'; object-src 'none'; frame-ancestors 'none'");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");

        if (request.isSecure()) {
            response.setHeader("Strict-Transport-Security",
                    "max-age=63072000; includeSubDomains");
        }
    }

    @Override
    public void destroy() {
        // No external resources to release.
    }
}
