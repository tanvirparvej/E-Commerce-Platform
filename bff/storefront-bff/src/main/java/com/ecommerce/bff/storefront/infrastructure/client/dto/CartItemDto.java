package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CartItemDto(
        String sku,
        UUID productId,
        String productName,
        long unitPriceCents,
        String currency,
        int quantity,
        long lineTotalCents,
        String imageUrl,
        Instant addedAt
) {
}
