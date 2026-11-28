package com.ecommerce.order.domain.exception;

import com.ecommerce.common.exception.DomainException;
import org.springframework.http.HttpStatus;

/**
 * Thrown when catalog-service lookup fails or is unavailable during checkout.
 */
public class CatalogLookupException extends DomainException {

    public CatalogLookupException(String message) {
        super(HttpStatus.BAD_GATEWAY, "CATALOG_LOOKUP_FAILED", message);
    }
}
