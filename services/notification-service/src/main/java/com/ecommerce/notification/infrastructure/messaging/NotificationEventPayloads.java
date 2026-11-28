package com.ecommerce.notification.infrastructure.messaging;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * Typed Kafka event payload contracts consumed by Notification Service.
 */
public final class NotificationEventPayloads {

    private NotificationEventPayloads() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UserRegisteredPayload(
            UUID userId,
            String email,
            String firstName,
            String lastName
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderConfirmedPayload(
            UUID orderId,
            String orderNumber,
            UUID userId,
            long totalCents,
            String currency,
            @JsonAlias({"recipientEmail", "userEmail"}) String email
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderCancelledPayload(
            UUID orderId,
            String orderNumber,
            UUID userId,
            String reason,
            @JsonAlias({"recipientEmail", "userEmail"}) String email
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PaymentFailedPayload(
            UUID orderId,
            String orderNumber,
            UUID userId,
            UUID paymentId,
            long amountCents,
            String currency,
            String reason,
            @JsonAlias({"recipientEmail", "userEmail"}) String email
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ShippingDispatchedPayload(
            UUID orderId,
            UUID userId,
            String carrier,
            String trackingNumber,
            @JsonAlias({"recipientEmail", "userEmail"}) String email
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ShippingDeliveredPayload(
            UUID orderId,
            UUID userId,
            String carrier,
            String trackingNumber,
            @JsonAlias({"recipientEmail", "userEmail"}) String email
    ) {
    }
}
