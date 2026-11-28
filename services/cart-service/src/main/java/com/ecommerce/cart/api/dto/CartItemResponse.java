package com.ecommerce.cart.api.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Read projection DTO for a single cart line item.
 */
public record CartItemResponse(
        String sku,
        UUID productId,
        String productName,
        long unitPriceCents,
        String currency,
        int quantity,
        long lineTotalCents,
        String imageUrl,
        Instant addedAt
) {
}
