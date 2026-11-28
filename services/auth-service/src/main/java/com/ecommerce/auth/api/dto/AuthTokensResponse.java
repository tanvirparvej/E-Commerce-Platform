package com.ecommerce.auth.api.dto;

/**
 * Token bundle returned upon registration, login, and refresh token rotation.
 */
public record AuthTokensResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {
    public static AuthTokensResponse bearer(String accessToken, String refreshToken, long expiresIn) {
        return new AuthTokensResponse(accessToken, refreshToken, "Bearer", expiresIn);
    }
}
