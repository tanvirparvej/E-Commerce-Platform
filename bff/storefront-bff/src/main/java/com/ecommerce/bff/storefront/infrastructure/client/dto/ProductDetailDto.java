package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductDetailDto(
        UUID productId,
        String slug,
        String name,
        String description,
        String categoryPath,
        String brandName,
        long minPriceCents,
        long maxPriceCents,
        String currency,
        String primaryImage,
        boolean inStock,
        Map<String, Object> attributes,
        List<VariantSummaryDto> variants,
        List<ImageSummaryDto> images
) {
}
