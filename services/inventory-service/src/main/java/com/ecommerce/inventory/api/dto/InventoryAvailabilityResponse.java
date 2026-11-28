package com.ecommerce.inventory.api.dto;

/**
 * Read-side SKU stock availability DTO returned by inventory query endpoints.
 */
public record InventoryAvailabilityResponse(
        String sku,
        String warehouseCode,
        int availableQty,
        int reservedQty,
        boolean inStock
) {
}
