package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record InventoryAvailabilityDto(
        String sku,
        int availableQty,
        Integer reservedQty,
        Boolean inStock
) {
    public boolean isInStock() {
        return inStock != null ? inStock : availableQty > 0;
    }
}
