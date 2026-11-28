package com.ecommerce.shipping.api.dto;

import com.ecommerce.shipping.domain.model.ShipmentEvent;
import com.ecommerce.shipping.domain.model.ShipmentStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Read DTO representing a single tracking milestone event on a shipment.
 */
public record ShipmentEventResponse(
        UUID id,
        ShipmentStatus status,
        String location,
        String description,
        Instant occurredAt
) {
    public static ShipmentEventResponse from(ShipmentEvent event) {
        return new ShipmentEventResponse(
                event.getId(),
                event.getStatus(),
                event.getLocation(),
                event.getDescription(),
                event.getOccurredAt()
        );
    }
}
