package com.ecommerce.cart.infrastructure.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * Payload carried inside the order.confirmed BaseEvent envelope.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderConfirmedPayload(
        UUID orderId,
        UUID userId
) {
}
