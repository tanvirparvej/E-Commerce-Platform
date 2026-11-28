package com.ecommerce.cart.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

/**
 * Thrown when catalog-service reports no SKU matching the requested code.
 */
public class SkuNotFoundException extends ResourceNotFoundException {

    public SkuNotFoundException(String sku) {
        super("SKU_NOT_FOUND", "SKU '" + sku + "' does not exist in catalog");
    }
}
