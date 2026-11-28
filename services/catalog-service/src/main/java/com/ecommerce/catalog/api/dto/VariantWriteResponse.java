package com.ecommerce.catalog.api.dto;

import java.util.UUID;

public record VariantWriteResponse(
        UUID id,
        UUID productId,
        String sku,
        String title,
        long priceCents,
        String currency,
        String status
) {
}
