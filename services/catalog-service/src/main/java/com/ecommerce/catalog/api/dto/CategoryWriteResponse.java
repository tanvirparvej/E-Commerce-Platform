package com.ecommerce.catalog.api.dto;

import java.time.Instant;
import java.util.UUID;

public record CategoryWriteResponse(
        UUID id,
        String name,
        String slug,
        String path,
        UUID parentId,
        int sortOrder,
        boolean active,
        Instant updatedAt
) {
}
