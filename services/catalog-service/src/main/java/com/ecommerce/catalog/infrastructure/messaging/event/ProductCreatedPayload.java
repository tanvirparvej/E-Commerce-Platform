package com.ecommerce.catalog.infrastructure.messaging.event;

import java.util.List;
import java.util.UUID;

public record ProductCreatedPayload(
        UUID productId,
        String slug,
        String name,
        UUID categoryId,
        UUID brandId,
        String status,
        List<SkuEventSummary> skus
) {
    public record SkuEventSummary(
            UUID variantId,
            String sku,
            long priceCents,
            String currency
    ) {
    }
}
