package com.ecommerce.auth.application.command;

/**
 * Command to rotate an existing refresh token.
 */
public record RefreshTokenCommand(
        String refreshToken
) {
}
