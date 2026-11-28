package com.ecommerce.cart.application.command;

import com.ecommerce.cart.api.dto.CartMapper;
import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.repository.CartRepository;
import org.springframework.stereotype.Service;

/**
 * Handles clearing a user's or guest's shopping cart in Redis.
 */
@Service
public class ClearCartCommandHandler {

    private final CartRepository cartRepository;

    public ClearCartCommandHandler(CartRepository cartRepository) {
        this.cartRepository = cartRepository;
    }

    public CartResponse handle(ClearCartCommand command) {
        cartRepository.deleteByOwner(command.owner());
        return CartMapper.toResponse(Cart.empty(command.owner()));
    }
}
