package com.ecommerce.order.infrastructure.messaging;

import java.util.List;
import java.util.UUID;

/**
 * Typed Kafka command and event payload contracts for the checkout Saga.
 */
public final class SagaEventPayloads {

    private SagaEventPayloads() {
    }

    public record OrderItemSnapshot(
            String sku,
            String productName,
            long unitPriceCents,
            int quantity,
            long lineTotalCents
    ) {
    }

    public record OrderCreatedEventPayload(
            UUID orderId,
            String orderNumber,
            UUID userId,
            long totalCents,
            String currency,
            List<OrderItemSnapshot> items
    ) {
    }

    public record OrderConfirmedEventPayload(
            UUID orderId,
            String orderNumber,
            UUID userId,
            long totalCents,
            String currency
    ) {
    }

    public record OrderCancelledEventPayload(
            UUID orderId,
            String orderNumber,
            UUID userId,
            String reason
    ) {
    }

    public record InventoryItemQuantity(
            String sku,
            int quantity
    ) {
    }

    public record InventoryReserveCmdPayload(
            UUID orderId,
            UUID userId,
            List<InventoryItemQuantity> items
    ) {
    }

    public record InventoryCommitCmdPayload(
            UUID orderId,
            List<InventoryItemQuantity> items
    ) {
    }

    public record InventoryReleaseCmdPayload(
            UUID orderId,
            String reason,
            List<InventoryItemQuantity> items
    ) {
    }

    public record PaymentAuthorizeCmdPayload(
            UUID orderId,
            UUID userId,
            long amountCents,
            String currency
    ) {
    }

    public record PaymentRefundCmdPayload(
            UUID orderId,
            UUID userId,
            long amountCents,
            String currency,
            String reason
    ) {
    }

    public record ShippingCreateCmdPayload(
            UUID orderId,
            UUID userId,
            String shippingAddressJson
    ) {
    }

    public record InventoryReservedEventPayload(
            UUID orderId
    ) {
    }

    public record InventoryReservationFailedEventPayload(
            UUID orderId,
            String reason
    ) {
    }

    public record PaymentSucceededEventPayload(
            UUID orderId,
            UUID paymentId
    ) {
    }

    public record PaymentFailedEventPayload(
            UUID orderId,
            String reason
    ) {
    }

    public record ShippingStatusEventPayload(
            UUID orderId,
            String trackingNumber
    ) {
    }
}
