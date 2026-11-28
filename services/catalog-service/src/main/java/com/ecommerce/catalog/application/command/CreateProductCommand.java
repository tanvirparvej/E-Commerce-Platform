package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.CreateVariantRequest;
import com.ecommerce.catalog.api.dto.ProductImageRequest;

import java.util.List;
import java.util.UUID;

public record CreateProductCommand(
        String name,
        String slug,
        String description,
        UUID categoryId,
        UUID brandId,
        String status,
        List<CreateVariantRequest> variants,
        List<ProductImageRequest> images
) {
}
