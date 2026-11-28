package com.ecommerce.catalog.api.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProductWriteResponse(
        UUID id,
        String name,
        String slug,
        UUID categoryId,
        UUID brandId,
        String status,
        List<VariantWriteResponse> variants,
        Instant updatedAt
) {
}
