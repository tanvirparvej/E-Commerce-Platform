package com.ecommerce.auth.domain.exception;

import com.ecommerce.common.exception.UnauthorizedException;

/**
 * Thrown when a bearer access token is malformed or fails signature verification.
 */
public class InvalidTokenException extends UnauthorizedException {

    public InvalidTokenException(String message) {
        super("INVALID_TOKEN", message);
    }
}
