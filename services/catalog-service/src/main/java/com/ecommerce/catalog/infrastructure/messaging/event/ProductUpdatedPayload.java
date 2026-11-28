package com.ecommerce.catalog.infrastructure.messaging.event;

import java.util.List;
import java.util.UUID;

public record ProductUpdatedPayload(
        UUID productId,
        String slug,
        String name,
        String status,
        List<ProductCreatedPayload.SkuEventSummary> skus
) {
}
