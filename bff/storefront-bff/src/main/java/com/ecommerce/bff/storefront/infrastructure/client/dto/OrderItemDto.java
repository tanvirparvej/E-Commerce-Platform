package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderItemDto(
        String sku,
        String productName,
        long unitPriceCents,
        int quantity,
        long lineTotalCents
) {
}
