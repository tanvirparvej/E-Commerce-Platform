package com.ecommerce.payment.infrastructure.messaging;

import java.util.UUID;

/**
 * Typed Kafka command and event payload contracts matching order-service Saga contracts.
 */
public final class PaymentEventPayloads {

    private PaymentEventPayloads() {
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

    public record PaymentRefundedEventPayload(
            UUID orderId,
            UUID paymentId,
            long amountCents
    ) {
    }
}
