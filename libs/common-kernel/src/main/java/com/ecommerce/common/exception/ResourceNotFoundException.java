package com.ecommerce.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested aggregate or resource cannot be found (HTTP 404).
 */
public class ResourceNotFoundException extends DomainException {

    public ResourceNotFoundException(String errorCode, String message) {
        super(HttpStatus.NOT_FOUND, errorCode, message);
    }
}
