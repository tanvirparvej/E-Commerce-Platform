package com.ecommerce.payment.application.command;

/**
 * CQRS command for processing an inbound provider webhook callback.
 */
public record ProcessWebhookCommand(
        String provider,
        String signatureHeader,
        String rawPayload,
        String correlationId
) {
}
