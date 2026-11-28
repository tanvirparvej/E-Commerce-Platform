package com.ecommerce.cart.application.query;

import com.ecommerce.cart.api.dto.CartMapper;
import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.repository.CartRepository;
import org.springframework.stereotype.Service;

/**
 * Handles reading a shopping cart from Redis (returning an empty cart view if none exists yet).
 */
@Service
public class GetCartQueryHandler {

    private final CartRepository cartRepository;

    public GetCartQueryHandler(CartRepository cartRepository) {
        this.cartRepository = cartRepository;
    }

    public CartResponse handle(GetCartQuery query) {
        Cart cart = cartRepository.findByOwner(query.owner())
                .orElseGet(() -> Cart.empty(query.owner()));
        return CartMapper.toResponse(cart);
    }
}
