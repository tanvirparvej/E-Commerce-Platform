package com.ecommerce.catalog.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record CreateVariantRequest(
        @NotBlank @Size(max = 100) String sku,
        @Size(max = 255) String title,
        @Min(0) long priceCents,
        @Size(min = 3, max = 3) String currency,
        Map<String, Object> attributes,
        String status
) {
}
