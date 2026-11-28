package com.ecommerce.cart.infrastructure.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * Catalog SKU snapshot returned by catalog-service batch lookup.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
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
