package com.ecommerce.shipping.application.command;

import java.util.UUID;

/**
 * CQRS command for idempotently creating a shipment for a confirmed order.
 */
public record CreateShipmentCommand(
        UUID eventId,
        UUID orderId,
        UUID userId,
        String shippingAddressJson,
        String correlationId
) {
}
