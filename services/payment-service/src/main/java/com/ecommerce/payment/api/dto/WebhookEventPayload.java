package com.ecommerce.payment.api.dto;

import java.util.UUID;

/**
 * Parsed inbound payment provider webhook JSON payload.
 */
public record WebhookEventPayload(
        UUID eventId,
        String eventType,
        UUID orderId,
        String providerTxId,
        String status,
        String reason
) {
}
