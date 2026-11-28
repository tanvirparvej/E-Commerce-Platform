package com.ecommerce.shipping.api.dto;

import com.ecommerce.shipping.domain.model.ShipmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for advancing a shipment's carrier tracking status.
 */
public record UpdateShipmentStatusRequest(
        @NotNull(message = "Shipment status is required")
        ShipmentStatus status,

        @Size(max = 200, message = "Location must not exceed 200 characters")
        String location,

        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description
) {
}
