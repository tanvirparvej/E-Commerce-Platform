package com.ecommerce.shipping.api.dto;

import com.ecommerce.shipping.domain.model.Shipment;
import com.ecommerce.shipping.domain.model.ShipmentStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read DTO representing shipment details and chronological tracking milestones.
 */
public record ShipmentResponse(
        UUID id,
        UUID orderId,
        UUID userId,
        String carrier,
        String trackingNumber,
        ShipmentStatus status,
        String addressJson,
        Instant shippedAt,
        Instant deliveredAt,
        Instant createdAt,
        Instant updatedAt,
        List<ShipmentEventResponse> events
) {
    public static ShipmentResponse from(Shipment shipment) {
        List<ShipmentEventResponse> eventResponses = shipment.getEvents().stream()
                .map(ShipmentEventResponse::from)
                .toList();
        return new ShipmentResponse(
                shipment.getId(),
                shipment.getOrderId(),
                shipment.getUserId(),
                shipment.getCarrier(),
                shipment.getTrackingNumber(),
                shipment.getStatus(),
                shipment.getAddressJson(),
                shipment.getShippedAt(),
                shipment.getDeliveredAt(),
                shipment.getCreatedAt(),
                shipment.getUpdatedAt(),
                eventResponses
        );
    }
}
