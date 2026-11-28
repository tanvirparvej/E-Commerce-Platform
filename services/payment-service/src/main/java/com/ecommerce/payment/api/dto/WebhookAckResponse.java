package com.ecommerce.payment.api.dto;

import java.util.UUID;

/**
 * Acknowledgement response returned by the payment webhook endpoint.
 */
public record WebhookAckResponse(
        String provider,
        UUID eventId,
        String eventType,
        String status
) {
}
