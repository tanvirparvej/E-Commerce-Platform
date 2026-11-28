package com.ecommerce.catalog.infrastructure.messaging.event;

public record InventoryStockChangedPayload(
        String sku,
        Integer availableQty,
        Boolean inStock
) {
    public boolean resolveInStock() {
        if (inStock != null) {
            return inStock;
        }
        return availableQty != null && availableQty > 0;
    }
}
