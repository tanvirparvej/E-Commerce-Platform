package com.ecommerce.cart.application.command;

import com.ecommerce.cart.domain.model.CartOwner;

/**
 * Command to set the quantity of an existing cart item.
 */
public record UpdateCartItemCommand(
        CartOwner owner,
        String sku,
        int quantity
) {
}
