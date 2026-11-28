package com.ecommerce.catalog.api.dto;

import java.util.UUID;

public record SkuSnapshotResponse(
        UUID productId,
        UUID variantId,
        String sku,
        String productName,
        String slug,
        long priceCents,
        String currency,
        String imageUrl,
        boolean active
) {
}
