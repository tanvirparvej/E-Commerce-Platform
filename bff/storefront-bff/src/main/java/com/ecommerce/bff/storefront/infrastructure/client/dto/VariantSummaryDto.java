package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Map;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VariantSummaryDto(
        UUID variantId,
        String sku,
        String title,
        long priceCents,
        String currency,
        Map<String, Object> attributes,
        String status
) {
}
