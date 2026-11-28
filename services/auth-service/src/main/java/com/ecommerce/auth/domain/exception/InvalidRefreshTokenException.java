package com.ecommerce.auth.domain.exception;

import com.ecommerce.common.exception.UnauthorizedException;

/**
 * Thrown when a refresh token is unknown, expired, or already revoked.
 */
public class InvalidRefreshTokenException extends UnauthorizedException {

    public InvalidRefreshTokenException() {
        super("INVALID_REFRESH_TOKEN", "Refresh token is invalid, expired, or revoked");
    }
}
