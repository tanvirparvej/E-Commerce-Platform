package com.ecommerce.auth.api.dto;

/**
 * Optional request body for logout when revoking a refresh token alongside blacklisting the access JWT.
 */
public record LogoutRequest(
        String refreshToken
) {
}
