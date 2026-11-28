package com.ecommerce.order.api.dto;

/**
 * Line item representation in order responses.
 */
public record OrderItemResponse(
        String sku,
        String productName,
        long unitPriceCents,
        int quantity,
        long lineTotalCents
) {
}
