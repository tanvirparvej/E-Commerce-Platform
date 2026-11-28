package com.ecommerce.catalog.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

import java.util.UUID;

public class BrandNotFoundException extends ResourceNotFoundException {

    public BrandNotFoundException(UUID brandId) {
        super("BRAND_NOT_FOUND", "Brand not found: " + brandId);
    }
}
