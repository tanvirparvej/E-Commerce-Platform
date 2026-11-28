package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductCardDto(
        UUID productId,
        String slug,
        String name,
        String categoryPath,
        String brandName,
        long minPriceCents,
        long maxPriceCents,
        String currency,
        String primaryImage,
        boolean inStock
) {
}
