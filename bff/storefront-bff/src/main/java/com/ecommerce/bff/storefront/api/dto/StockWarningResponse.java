package com.ecommerce.bff.storefront.api.dto;

public record StockWarningResponse(
        String sku,
        String productName,
        int requestedQty,
        int availableQty,
        String message
) {
}
