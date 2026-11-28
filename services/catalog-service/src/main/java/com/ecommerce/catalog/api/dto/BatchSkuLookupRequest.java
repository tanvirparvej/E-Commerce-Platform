package com.ecommerce.catalog.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record BatchSkuLookupRequest(
        @NotEmpty(message = "skus list must not be empty")
        List<@NotBlank(message = "sku must not be blank") String> skus
) {
}
