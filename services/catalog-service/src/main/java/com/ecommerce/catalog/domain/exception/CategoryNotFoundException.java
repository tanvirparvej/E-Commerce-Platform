package com.ecommerce.catalog.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

import java.util.UUID;

public class CategoryNotFoundException extends ResourceNotFoundException {

    public CategoryNotFoundException(UUID categoryId) {
        super("CATEGORY_NOT_FOUND", "Category not found: " + categoryId);
    }
}
