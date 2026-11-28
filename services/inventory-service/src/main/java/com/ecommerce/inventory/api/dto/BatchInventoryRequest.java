package com.ecommerce.inventory.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Request payload for batch SKU availability lookups.
 */
public record BatchInventoryRequest(
        @NotEmpty(message = "skus must not be empty")
        List<@NotBlank(message = "sku must not be blank") String> skus
) {
}
