package com.ecommerce.catalog.infrastructure.messaging.event;

import java.util.UUID;

public record SkuPriceChangedPayload(
        UUID productId,
        UUID variantId,
        String sku,
        long oldPriceCents,
        long newPriceCents,
        String currency
) {
}
