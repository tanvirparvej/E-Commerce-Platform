package com.ecommerce.bff.storefront.infrastructure.context;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Thread-local holder for incoming storefront request headers propagated to downstream RestClient calls.
 */
public final class BffRequestContext {

    public static final String GUEST_TOKEN_HEADER = "X-Guest-Token";

    private static final ThreadLocal<Headers> HOLDER = new ThreadLocal<>();

    private BffRequestContext() {
    }

    public record Headers(String authorization, String guestToken) {
    }

    public static void set(String authorization, String guestToken) {
        HOLDER.set(new Headers(normalize(authorization), normalize(guestToken)));
    }

    public static void set(Headers headers) {
        if (headers == null) {
            HOLDER.remove();
        } else {
            HOLDER.set(headers);
        }
    }

    public static Headers get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    /**
     * Captures the effective Authorization and X-Guest-Token headers on the current thread.
     */
    public static Headers snapshot() {
        return new Headers(currentAuthorization(), currentGuestToken());
    }

    public static String currentAuthorization() {
        Headers current = HOLDER.get();
        if (current != null && current.authorization() != null) {
            return current.authorization();
        }
        String fromServlet = headerFromServletRequest(HttpHeaders.AUTHORIZATION);
        if (fromServlet != null) {
            return fromServlet;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth && jwtAuth.getToken() != null) {
            String tokenValue = normalize(jwtAuth.getToken().getTokenValue());
            if (tokenValue != null) {
                return "Bearer " + tokenValue;
            }
        }
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String tokenValue = normalize(jwt.getTokenValue());
            if (tokenValue != null) {
                return "Bearer " + tokenValue;
            }
        }
        return null;
    }

    public static String currentGuestToken() {
        Headers current = HOLDER.get();
        if (current != null && current.guestToken() != null) {
            return current.guestToken();
        }
        return headerFromServletRequest(GUEST_TOKEN_HEADER);
    }

    private static String headerFromServletRequest(String headerName) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttrs) {
            HttpServletRequest request = servletAttrs.getRequest();
            return normalize(request.getHeader(headerName));
        }
        return null;
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
