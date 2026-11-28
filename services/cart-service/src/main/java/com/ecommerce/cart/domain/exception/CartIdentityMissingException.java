package com.ecommerce.cart.domain.exception;

import com.ecommerce.common.exception.DomainException;
import org.springframework.http.HttpStatus;

/**
 * Thrown when neither an authenticated JWT nor an X-Guest-Token header is provided.
 */
public class CartIdentityMissingException extends DomainException {

    public CartIdentityMissingException() {
        super(
                HttpStatus.UNAUTHORIZED,
                "CART_IDENTITY_REQUIRED",
                "Either an authenticated JWT or X-Guest-Token header is required"
        );
    }
}
