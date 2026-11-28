package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CartDto(
        String ownerId,
        String ownerType,
        List<CartItemDto> items,
        int itemCount,
        int totalQuantity,
        long subtotalCents,
        String currency,
        Instant updatedAt
) {
}
