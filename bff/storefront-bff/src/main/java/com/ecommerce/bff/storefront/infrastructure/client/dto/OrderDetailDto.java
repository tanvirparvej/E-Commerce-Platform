package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderDetailDto(
        UUID orderId,
        String orderNumber,
        UUID userId,
        String status,
        long subtotalCents,
        long taxCents,
        long shippingCents,
        long discountCents,
        long totalCents,
        String currency,
        ShippingAddressDto shippingAddress,
        List<OrderItemDto> items,
        String failureReason,
        String sagaStep,
        String trackingNumber,
        Instant createdAt,
        Instant updatedAt
) {
}
