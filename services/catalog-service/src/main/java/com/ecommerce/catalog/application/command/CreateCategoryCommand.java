package com.ecommerce.catalog.application.command;

import java.util.UUID;

public record CreateCategoryCommand(
        String name,
        String slug,
        UUID parentId,
        String description,
        int sortOrder
) {
}
