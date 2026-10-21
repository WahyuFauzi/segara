package io.segara.app.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Marks authentication responses as non-cacheable so tokens and credential
 * errors are never stored by browsers or intermediary caches.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AuthResponseHeadersFilter extends OncePerRequestFilter {

    private static final String AUTH_PATH_PREFIX = "/v1/auth/";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (request.getRequestURI().startsWith(AUTH_PATH_PREFIX)) {
            response.setHeader(
                    "Cache-Control", "no-store, no-cache, must-revalidate, private");
            response.setHeader("Pragma", "no-cache");
            response.setHeader("Expires", "0");
        }
        filterChain.doFilter(request, response);
    }
}
