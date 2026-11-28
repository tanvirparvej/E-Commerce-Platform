package com.ecommerce.auth.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for rotating a refresh token.
 */
public record RefreshTokenRequest(
        @NotBlank(message = "Refresh token is required")
        String refreshToken
) {
}
