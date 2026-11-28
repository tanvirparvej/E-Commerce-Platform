package com.ecommerce.bff.storefront.api.dto;

import com.ecommerce.bff.storefront.infrastructure.client.dto.UserAddressDto;

import java.util.List;

public record CheckoutSummaryResponse(
        List<CheckoutItemResponse> items,
        int itemCount,
        int totalQuantity,
        long subtotalCents,
        String currency,
        List<UserAddressDto> addresses,
        UserAddressDto defaultAddress,
        boolean addressesAvailable,
        boolean inventoryAvailable,
        boolean hasStockWarnings,
        List<StockWarningResponse> stockWarnings,
        boolean canCheckout
) {
}
