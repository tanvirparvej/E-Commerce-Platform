package com.ecommerce.auth.domain.exception;

import com.ecommerce.common.exception.UnauthorizedException;

/**
 * Thrown when login credentials do not match any active account.
 */
public class InvalidCredentialsException extends UnauthorizedException {

    public InvalidCredentialsException() {
        super("INVALID_CREDENTIALS", "Invalid email or password");
    }
}
