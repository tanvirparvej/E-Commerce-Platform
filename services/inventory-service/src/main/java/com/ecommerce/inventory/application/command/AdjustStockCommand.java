package com.ecommerce.inventory.application.command;

/**
 * Command for admin/seller stock adjustment (restock or write-off).
 */
public record AdjustStockCommand(
        String sku,
        String warehouseCode,
        int delta,
        String reason,
        String referenceId
) {
}
