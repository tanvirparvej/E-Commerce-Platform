package com.ecommerce.bff.storefront.api.dto;

import java.util.UUID;

public record CheckoutItemResponse(
        String sku,
        UUID productId,
        String productName,
        long unitPriceCents,
        String currency,
        int quantity,
        long lineTotalCents,
        String imageUrl,
        boolean inStock,
        Integer availableQty
) {
}
