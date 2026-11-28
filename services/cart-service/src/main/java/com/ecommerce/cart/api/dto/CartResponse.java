package com.ecommerce.cart.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Read projection DTO representing a user's or guest's shopping cart.
 */
public record CartResponse(
        String ownerId,
        String ownerType,
        List<CartItemResponse> items,
        int itemCount,
        int totalQuantity,
        long subtotalCents,
        String currency,
        Instant updatedAt
) {
}
