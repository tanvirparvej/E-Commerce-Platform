package com.ecommerce.shipping.application.command;

import com.ecommerce.shipping.domain.model.ShipmentStatus;

import java.util.UUID;

/**
 * CQRS command for advancing a shipment through its carrier lifecycle.
 */
public record UpdateShipmentStatusCommand(
        UUID shipmentId,
        ShipmentStatus targetStatus,
        String location,
        String description,
        String correlationId
) {
}
