package com.ecommerce.catalog.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record UpdateCategoryRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 180) String slug,
        UUID parentId,
        String description,
        Integer sortOrder,
        Boolean active
) {
}
