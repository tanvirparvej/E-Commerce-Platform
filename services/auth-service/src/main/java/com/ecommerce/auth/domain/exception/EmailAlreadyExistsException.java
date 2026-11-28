package com.ecommerce.auth.domain.exception;

import com.ecommerce.common.exception.ConflictException;

/**
 * Thrown when attempting to register with an email address already in use.
 */
public class EmailAlreadyExistsException extends ConflictException {

    public EmailAlreadyExistsException(String email) {
        super("EMAIL_ALREADY_EXISTS", "An account with email '" + email + "' already exists");
    }
}
