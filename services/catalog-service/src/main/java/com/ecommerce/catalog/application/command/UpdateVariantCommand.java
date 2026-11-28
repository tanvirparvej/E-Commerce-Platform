package com.ecommerce.catalog.application.command;

import java.util.Map;
import java.util.UUID;

public record UpdateVariantCommand(
        UUID productId,
        UUID variantId,
        String title,
        long priceCents,
        String currency,
        Map<String, Object> attributes,
        String status
) {
}
