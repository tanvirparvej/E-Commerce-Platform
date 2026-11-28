package com.ecommerce.bff.storefront.api.dto;

import java.util.Map;
import java.util.UUID;

public record VariantStockResponse(
        UUID variantId,
        String sku,
        String title,
        long priceCents,
        String currency,
        Map<String, Object> attributes,
        String status,
        boolean inStock,
        Integer availableQty
) {
}
