package com.ecommerce.auth.application.command;

/**
 * Command to log out by blacklisting the access JWT jti and revoking the refresh token.
 */
public record LogoutCommand(
        String accessToken,
        String refreshToken
) {
}
