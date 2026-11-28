package com.ecommerce.auth.domain.exception;

import com.ecommerce.common.exception.DomainException;
import org.springframework.http.HttpStatus;

/**
 * Thrown when consecutive failed login attempts exceed the configured brute-force threshold.
 */
public class AccountLockedException extends DomainException {

    public AccountLockedException() {
        super(
                HttpStatus.TOO_MANY_REQUESTS,
                "TOO_MANY_LOGIN_ATTEMPTS",
                "Too many failed login attempts. Please try again later."
        );
    }
}
