package com.ecommerce.catalog.application.command;

import java.util.UUID;

public record UpdateCategoryCommand(
        UUID categoryId,
        String name,
        String slug,
        UUID parentId,
        String description,
        int sortOrder,
        boolean active
) {
}
