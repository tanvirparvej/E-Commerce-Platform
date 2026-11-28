package com.ecommerce.catalog.application.command;

import java.util.Map;
import java.util.UUID;

public record AddVariantCommand(
        UUID productId,
        String sku,
        String title,
        long priceCents,
        String currency,
        Map<String, Object> attributes,
        String status
) {
}
