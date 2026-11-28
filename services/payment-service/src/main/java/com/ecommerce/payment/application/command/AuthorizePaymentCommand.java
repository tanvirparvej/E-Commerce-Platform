package com.ecommerce.payment.application.command;

import java.util.UUID;

/**
 * CQRS command to authorize payment for an order.
 */
public record AuthorizePaymentCommand(
        UUID eventId,
        UUID orderId,
        UUID userId,
        long amountCents,
        String currency,
        String correlationId
) {
}
