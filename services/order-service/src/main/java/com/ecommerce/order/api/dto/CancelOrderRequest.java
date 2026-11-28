package com.ecommerce.order.api.dto;

/**
 * Optional request body for cancelling an order.
 */
public record CancelOrderRequest(
        String reason
) {
}
