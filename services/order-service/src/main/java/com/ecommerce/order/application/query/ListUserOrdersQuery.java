package com.ecommerce.order.application.query;

import com.ecommerce.order.domain.model.OrderStatus;

import java.util.UUID;

/**
 * CQRS query for listing an authenticated user's orders from the read projection.
 */
public record ListUserOrdersQuery(
        UUID userId,
        OrderStatus status,
        int page,
        int size
) {
}
