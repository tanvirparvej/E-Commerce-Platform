package com.ecommerce.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an authenticated principal lacks ownership or required roles (HTTP 403).
 */
public class ForbiddenException extends DomainException {

    public ForbiddenException(String errorCode, String message) {
        super(HttpStatus.FORBIDDEN, errorCode, message);
    }
}
