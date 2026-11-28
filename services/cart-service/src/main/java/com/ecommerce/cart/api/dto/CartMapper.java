package com.ecommerce.cart.api.dto;

import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.model.CartItem;

import java.util.List;

/**
 * Maps domain {@link Cart} aggregates to {@link CartResponse} DTOs.
 */
public final class CartMapper {

    private CartMapper() {
    }

    public static CartResponse toResponse(Cart cart) {
        List<CartItemResponse> itemResponses = cart.getItems().stream()
                .map(CartMapper::toItemResponse)
                .toList();

        return new CartResponse(
                cart.getOwnerId(),
                cart.getOwnerType() != null ? cart.getOwnerType().name() : null,
                itemResponses,
                itemResponses.size(),
                cart.totalQuantity(),
                cart.subtotalCents(),
                cart.resolvedCurrency(),
                cart.getUpdatedAt()
        );
    }

    private static CartItemResponse toItemResponse(CartItem item) {
        return new CartItemResponse(
                item.sku(),
                item.productId(),
                item.productName(),
                item.unitPriceCents(),
                item.currency(),
                item.quantity(),
                item.lineTotalCents(),
                item.imageUrl(),
                item.addedAt()
        );
    }
}
