package com.ecommerce.cart.domain.exception;

import com.ecommerce.common.exception.DomainException;
import org.springframework.http.HttpStatus;

/**
 * Thrown when catalog-service cannot be reached or returns an unexpected error.
 */
public class CatalogServiceUnavailableException extends DomainException {

    public CatalogServiceUnavailableException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "CATALOG_SERVICE_UNAVAILABLE", message);
    }
}
