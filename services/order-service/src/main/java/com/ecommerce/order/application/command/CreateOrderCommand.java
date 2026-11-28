package com.ecommerce.order.application.command;

import com.ecommerce.order.api.dto.CreateOrderRequest;

import java.util.UUID;

/**
 * Write-side command representing an authenticated user's request to create an order.
 */
public record CreateOrderCommand(
        UUID userId,
        String idempotencyKey,
        CreateOrderRequest request
) {
}
