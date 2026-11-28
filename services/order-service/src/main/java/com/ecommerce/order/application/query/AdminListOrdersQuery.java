package com.ecommerce.order.application.query;

import com.ecommerce.order.domain.model.OrderStatus;

import java.time.Instant;

/**
 * Admin CQRS query for filtering orders across all users from {@code order_summary_view}.
 */
public record AdminListOrdersQuery(
        OrderStatus status,
        Instant from,
        Instant to,
        int page,
        int size
) {
}
