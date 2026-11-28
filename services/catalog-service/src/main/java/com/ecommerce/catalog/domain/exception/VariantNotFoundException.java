package com.ecommerce.catalog.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

import java.util.UUID;

public class VariantNotFoundException extends ResourceNotFoundException {

    public VariantNotFoundException(UUID productId, UUID variantId) {
        super("VARIANT_NOT_FOUND", "Variant " + variantId + " not found for product " + productId);
    }
}
