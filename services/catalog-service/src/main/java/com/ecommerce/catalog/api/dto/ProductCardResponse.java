package com.ecommerce.catalog.api.dto;

import java.util.UUID;

public record ProductCardResponse(
        UUID productId,
        String slug,
        String name,
        String categoryPath,
        String brandName,
        long minPriceCents,
        long maxPriceCents,
        String currency,
        String primaryImage,
        boolean inStock
) {
}
