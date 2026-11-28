package com.ecommerce.order.application.command;

import java.util.UUID;

/**
 * Write-side command requesting cancellation of an order.
 */
public record CancelOrderCommand(
        UUID orderId,
        UUID requesterId,
        boolean admin,
        String reason
) {
}
