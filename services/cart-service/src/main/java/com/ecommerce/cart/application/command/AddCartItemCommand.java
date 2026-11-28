package com.ecommerce.cart.application.command;

import com.ecommerce.cart.domain.model.CartOwner;

/**
 * Command to add a SKU (or increment its quantity) in a cart.
 */
public record AddCartItemCommand(
        CartOwner owner,
        String sku,
        int quantity
) {
}
