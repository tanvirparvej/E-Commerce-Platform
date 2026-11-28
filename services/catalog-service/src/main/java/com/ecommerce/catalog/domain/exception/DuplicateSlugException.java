package com.ecommerce.catalog.domain.exception;

import com.ecommerce.common.exception.ConflictException;

public class DuplicateSlugException extends ConflictException {

    public DuplicateSlugException(String resourceType, String slug) {
        super("DUPLICATE_SLUG", resourceType + " slug already exists: " + slug);
    }
}
