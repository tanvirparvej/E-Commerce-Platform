package com.ecommerce.order.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Write-side command payload for creating a new order.
 */
public record CreateOrderRequest(
        @NotEmpty(message = "Order must contain at least one item")
        @Size(max = 100, message = "Order cannot contain more than 100 distinct items")
        @Valid
        List<OrderItemRequest> items,

        @NotNull(message = "Shipping address is required")
        @Valid
        ShippingAddressDto shippingAddress,

        String currency
) {
}
