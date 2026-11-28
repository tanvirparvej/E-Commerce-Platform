package com.ecommerce.bff.storefront.infrastructure.context;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Captures incoming Authorization and X-Guest-Token headers into {@link BffRequestContext} for downstream propagation.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class BffHeaderContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        BffRequestContext.set(
                request.getHeader(HttpHeaders.AUTHORIZATION),
                request.getHeader(BffRequestContext.GUEST_TOKEN_HEADER)
        );
        try {
            filterChain.doFilter(request, response);
        } finally {
            BffRequestContext.clear();
        }
    }
}
