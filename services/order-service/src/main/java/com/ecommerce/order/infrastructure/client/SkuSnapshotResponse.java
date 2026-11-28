package com.ecommerce.order.infrastructure.client;

import java.util.UUID;

/**
 * Authoritative SKU pricing and metadata snapshot returned by catalog-service.
 */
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
