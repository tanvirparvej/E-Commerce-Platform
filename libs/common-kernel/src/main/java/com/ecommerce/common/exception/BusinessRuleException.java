package com.ecommerce.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a domain invariant or business rule is violated (HTTP 422).
 */
public class BusinessRuleException extends DomainException {

    public BusinessRuleException(String errorCode, String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, errorCode, message);
    }
}
