package com.ecommerce.cart.domain.model;

/**
 * Distinguishes authenticated user carts from anonymous guest carts.
 */
public enum CartOwnerType {
    USER,
    GUEST
}
