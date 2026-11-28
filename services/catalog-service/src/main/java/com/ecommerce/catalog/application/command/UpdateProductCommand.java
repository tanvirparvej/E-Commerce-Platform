package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.ProductImageRequest;

import java.util.List;
import java.util.UUID;

public record UpdateProductCommand(
        UUID productId,
        String name,
        String slug,
        String description,
        UUID categoryId,
        UUID brandId,
        String status,
        List<ProductImageRequest> images
) {
}
