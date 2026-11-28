package com.ecommerce.cart.application.command;

import com.ecommerce.cart.domain.model.CartOwner;

/**
 * Command to remove all items from a cart.
 */
public record ClearCartCommand(CartOwner owner) {
}
