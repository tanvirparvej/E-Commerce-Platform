package com.ecommerce.inventory.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Admin/Seller stock adjustment request payload.
 */
public record AdjustInventoryRequest(
        @NotBlank(message = "sku is required")
        String sku,
        String warehouseCode,
        @NotNull(message = "delta is required")
        Integer delta,
        @NotBlank(message = "reason is required")
        String reason,
        String referenceId
) {
}
