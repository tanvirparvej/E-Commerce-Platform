package com.ecommerce.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown on authentication failures or invalid/expired tokens (HTTP 401).
 */
public class UnauthorizedException extends DomainException {

    public UnauthorizedException(String errorCode, String message) {
        super(HttpStatus.UNAUTHORIZED, errorCode, message);
    }
}
