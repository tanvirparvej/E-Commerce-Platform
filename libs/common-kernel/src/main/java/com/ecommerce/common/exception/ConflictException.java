package com.ecommerce.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown on state conflict, duplicate key, or optimistic lock collision (HTTP 409).
 */
public class ConflictException extends DomainException {

    public ConflictException(String errorCode, String message) {
        super(HttpStatus.CONFLICT, errorCode, message);
    }
}
