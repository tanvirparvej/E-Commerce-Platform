package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ShipmentSummaryDto(
        UUID id,
        UUID orderId,
        String carrier,
        String trackingNumber,
        String status,
        Instant shippedAt,
        Instant deliveredAt,
        List<ShipmentEventDto> events
) {
}
