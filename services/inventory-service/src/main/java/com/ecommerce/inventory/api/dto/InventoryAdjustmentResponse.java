package com.ecommerce.inventory.api.dto;

/**
 * Write-side response returned after an admin/seller stock adjustment.
 */
public record InventoryAdjustmentResponse(
        String sku,
        String warehouseCode,
        int availableQty,
        int reservedQty,
        boolean inStock,
        int delta,
        String reason,
        String referenceId
) {
}
