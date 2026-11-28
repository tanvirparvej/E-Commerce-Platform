package com.ecommerce.cart.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

/**
 * Thrown when a requested SKU is not present in the user's or guest's cart.
 */
public class CartItemNotFoundException extends ResourceNotFoundException {

    public CartItemNotFoundException(String sku) {
        super("CART_ITEM_NOT_FOUND", "Cart item with SKU '" + sku + "' was not found");
    }
}
