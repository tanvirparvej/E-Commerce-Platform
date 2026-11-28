package com.ecommerce.bff.storefront.api.dto;

import com.ecommerce.bff.storefront.infrastructure.client.dto.ImageSummaryDto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ProductDetailBffResponse(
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
        boolean inventoryAvailable,
        Map<String, Object> attributes,
        List<VariantStockResponse> variants,
        List<ImageSummaryDto> images
) {
}
