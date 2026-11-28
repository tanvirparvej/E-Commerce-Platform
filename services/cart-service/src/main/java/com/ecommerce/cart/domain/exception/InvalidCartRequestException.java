package com.ecommerce.cart.domain.exception;

import com.ecommerce.common.exception.DomainException;
import org.springframework.http.HttpStatus;

/**
 * Thrown when a cart request is missing a required header or parameter.
 */
public class InvalidCartRequestException extends DomainException {

    public InvalidCartRequestException(String errorCode, String message) {
        super(HttpStatus.BAD_REQUEST, errorCode, message);
    }
}
