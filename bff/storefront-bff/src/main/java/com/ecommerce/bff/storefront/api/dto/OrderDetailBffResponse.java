package com.ecommerce.bff.storefront.api.dto;

import com.ecommerce.bff.storefront.infrastructure.client.dto.OrderItemDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.PaymentSummaryDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ShipmentSummaryDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ShippingAddressDto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderDetailBffResponse(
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
        Instant updatedAt,
        PaymentSummaryDto payment,
        boolean paymentAvailable,
        ShipmentSummaryDto shipment,
        boolean shippingAvailable
) {
}
