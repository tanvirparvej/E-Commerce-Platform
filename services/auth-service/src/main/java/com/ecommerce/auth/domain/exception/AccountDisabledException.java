package com.ecommerce.auth.domain.exception;

import com.ecommerce.common.exception.ForbiddenException;

/**
 * Thrown when an account is disabled or locked and cannot authenticate.
 */
public class AccountDisabledException extends ForbiddenException {

    public AccountDisabledException() {
        super("ACCOUNT_DISABLED", "Account is not active");
    }
}
