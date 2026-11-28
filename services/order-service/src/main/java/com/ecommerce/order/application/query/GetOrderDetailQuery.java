package com.ecommerce.order.application.query;

import java.util.UUID;

/**
 * CQRS query for retrieving full details of a single order with ownership verification.
 */
public record GetOrderDetailQuery(
        UUID orderId,
        UUID requesterId,
        boolean admin
) {
}
