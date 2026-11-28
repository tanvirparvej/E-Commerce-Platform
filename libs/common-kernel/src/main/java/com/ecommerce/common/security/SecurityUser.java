package com.ecommerce.common.security;

import java.util.Set;
import java.util.UUID;

/**
 * Authenticated user principal extracted from JWT claims (zero DB lookup required).
 */
public record SecurityUser(
        UUID userId,
        String email,
        Set<String> roles
) {
    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }
}
