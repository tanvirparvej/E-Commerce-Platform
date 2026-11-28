package com.ecommerce.order.api.dto;

import com.ecommerce.order.domain.model.OrderStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Full order detail response combining order items, address snapshot, Saga step, and tracking.
 */
public record OrderDetailResponse(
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
        ShippingAddressDto shippingAddress,
        List<OrderItemResponse> items,
        String failureReason,
        String sagaStep,
        String trackingNumber,
        Instant createdAt,
        Instant updatedAt
) {
}
