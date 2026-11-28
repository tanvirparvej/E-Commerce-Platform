package com.ecommerce.cart.application.command;

import com.ecommerce.cart.domain.model.CartOwner;

/**
 * Command to remove a single SKU from the cart.
 */
public record RemoveCartItemCommand(
        CartOwner owner,
        String sku
) {
}
