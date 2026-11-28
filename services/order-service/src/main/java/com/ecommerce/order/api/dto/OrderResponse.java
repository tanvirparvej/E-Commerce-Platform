package com.ecommerce.order.api.dto;

import com.ecommerce.order.domain.model.Order;
import com.ecommerce.order.domain.model.OrderStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Command response returned after creating or cancelling an order.
 */
public record OrderResponse(
        UUID orderId,
        String orderNumber,
        UUID userId,
        OrderStatus status,
        long subtotalCents,
        long taxCents,
        long shippingCents,
        long discountCents,
        long totalCents,
        String currency,
        List<OrderItemResponse> items,
        Instant createdAt
) {
    public static OrderResponse from(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(i -> new OrderItemResponse(
                        i.getSku(),
                        i.getProductName(),
                        i.getUnitPriceCents(),
                        i.getQuantity(),
                        i.getLineTotalCents()
                ))
                .toList();
        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUserId(),
                order.getStatus(),
                order.getSubtotalCents(),
                order.getTaxCents(),
                order.getShippingCents(),
                order.getDiscountCents(),
                order.getTotalCents(),
                order.getCurrency(),
                itemResponses,
                order.getCreatedAt()
        );
    }
}
