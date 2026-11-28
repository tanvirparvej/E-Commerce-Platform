package com.ecommerce.catalog.domain.exception;

import com.ecommerce.common.exception.ConflictException;

public class DuplicateSkuException extends ConflictException {

    public DuplicateSkuException(String sku) {
        super("DUPLICATE_SKU", "SKU already exists: " + sku);
    }
}
