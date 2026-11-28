package com.ecommerce.cart.api.dto;

import jakarta.validation.constraints.Min;

/**
 * Request payload to update the exact quantity of an existing cart item.
 */
public record UpdateCartItemRequest(
        @Min(value = 1, message = "Quantity must be at least 1")
        int quantity
) {
}
