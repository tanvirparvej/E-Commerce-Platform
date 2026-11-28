package com.ecommerce.common.security;

import com.ecommerce.common.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Extracts {@link SecurityUser} from Spring Security JWT tokens.
 */
public final class SecurityUserExtractor {

    private SecurityUserExtractor() {
    }

    public static SecurityUser from(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            return from(jwtAuth.getToken());
        }
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return from(jwt);
        }
        throw new UnauthorizedException("INVALID_AUTHENTICATION", "Missing or invalid JWT authentication");
    }

    public static SecurityUser from(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new UnauthorizedException("INVALID_JWT_SUBJECT", "JWT subject claim (sub) is missing");
        }
        UUID userId;
        try {
            userId = UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedException("INVALID_JWT_SUBJECT", "JWT subject claim (sub) must be a valid UUID");
        }
        String email = jwt.getClaimAsString("email");
        Object rawRoles = jwt.getClaims().get("roles");
        Set<String> roles = extractRoles(rawRoles);
        return new SecurityUser(userId, email, roles);
    }

    private static Set<String> extractRoles(Object rawRoles) {
        if (rawRoles instanceof Collection<?> collection) {
            return collection.stream()
                    .map(Object::toString)
                    .collect(Collectors.toUnmodifiableSet());
        }
        return Collections.emptySet();
    }
}
