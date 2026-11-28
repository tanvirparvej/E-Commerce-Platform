package com.ecommerce.cart.domain.repository;

import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.model.CartOwner;

import java.util.Optional;

/**
 * Persistence contract for shopping carts.
 */
public interface CartRepository {

    Optional<Cart> findByOwner(CartOwner owner);

    void save(CartOwner owner, Cart cart);

    void deleteByOwner(CartOwner owner);
}
