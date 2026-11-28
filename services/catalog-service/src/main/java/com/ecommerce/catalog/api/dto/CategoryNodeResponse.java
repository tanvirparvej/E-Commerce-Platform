package com.ecommerce.catalog.api.dto;

import java.util.List;
import java.util.UUID;

public record CategoryNodeResponse(
        UUID id,
        String name,
        String slug,
        String path,
        int sortOrder,
        List<CategoryNodeResponse> children
) {
}
