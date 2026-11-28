package com.ecommerce.payment.application.command;

import java.util.UUID;

/**
 * CQRS command to refund an authorized payment as a compensating Saga action.
 */
public record RefundPaymentCommand(
        UUID eventId,
        UUID orderId,
        UUID userId,
        long amountCents,
        String currency,
        String reason,
        String correlationId
) {
}
