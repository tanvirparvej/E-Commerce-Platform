package com.ecommerce.catalog.api.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ProductDetailResponse(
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
        List<VariantSummaryResponse> variants,
        List<ImageSummaryResponse> images
) {
}
