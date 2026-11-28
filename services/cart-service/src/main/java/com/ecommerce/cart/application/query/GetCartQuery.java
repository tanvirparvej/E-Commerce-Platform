package com.ecommerce.cart.application.query;

import com.ecommerce.cart.domain.model.CartOwner;

/**
 * Query to retrieve a cart for an authenticated user or guest token.
 */
public record GetCartQuery(CartOwner owner) {
}
