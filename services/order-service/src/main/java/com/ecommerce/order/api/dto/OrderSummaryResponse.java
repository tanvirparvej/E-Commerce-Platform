package com.ecommerce.order.api.dto;

import com.ecommerce.order.domain.model.OrderStatus;
import com.ecommerce.order.domain.model.OrderSummaryView;

import java.time.Instant;
import java.util.UUID;

/**
 * CQRS read-side projection DTO for paginated order listings.
 */
public record OrderSummaryResponse(
        UUID orderId,
        String orderNumber,
        UUID userId,
        OrderStatus status,
        int itemCount,
        long totalCents,
        String primaryItemName,
        String primaryItemImage,
        String trackingNumber,
        Instant createdAt
) {
    public static OrderSummaryResponse from(OrderSummaryView view) {
        return new OrderSummaryResponse(
                view.getOrderId(),
                view.getOrderNumber(),
                view.getUserId(),
                view.getStatus(),
                view.getItemCount(),
                view.getTotalCents(),
                view.getPrimaryItemName(),
                view.getPrimaryItemImage(),
                view.getTrackingNumber(),
                view.getCreatedAt()
        );
    }
}
