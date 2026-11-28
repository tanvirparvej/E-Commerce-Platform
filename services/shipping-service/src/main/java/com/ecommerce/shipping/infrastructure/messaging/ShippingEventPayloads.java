package com.ecommerce.shipping.infrastructure.messaging;

import java.util.UUID;

/**
 * Typed Kafka command and event payload contracts matching order-service Saga schemas.
 */
public final class ShippingEventPayloads {

    private ShippingEventPayloads() {
    }

    public record ShippingCreateCmdPayload(
            UUID orderId,
            UUID userId,
            String shippingAddressJson
    ) {
    }

    public record ShippingStatusEventPayload(
            UUID orderId,
            String trackingNumber
    ) {
    }
}
