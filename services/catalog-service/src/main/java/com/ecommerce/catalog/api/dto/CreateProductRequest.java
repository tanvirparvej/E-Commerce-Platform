package com.ecommerce.catalog.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateProductRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 220) String slug,
        String description,
        @NotNull UUID categoryId,
        UUID brandId,
        String status,
        @NotEmpty @Valid List<CreateVariantRequest> variants,
        @Valid List<ProductImageRequest> images
) {
}
