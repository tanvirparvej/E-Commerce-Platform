package com.ecommerce.catalog.api.dto;

import java.util.Map;
import java.util.UUID;

public record VariantSummaryResponse(
        UUID variantId,
        String sku,
        String title,
        long priceCents,
        String currency,
        Map<String, Object> attributes,
        String status
) {
}
