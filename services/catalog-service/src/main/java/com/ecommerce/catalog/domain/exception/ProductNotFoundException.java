package com.ecommerce.catalog.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

import java.util.UUID;

public class ProductNotFoundException extends ResourceNotFoundException {

    public ProductNotFoundException(UUID productId) {
        super("PRODUCT_NOT_FOUND", "Product not found: " + productId);
    }

    public ProductNotFoundException(String slug) {
        super("PRODUCT_NOT_FOUND", "Product not found with slug: " + slug);
    }
}
