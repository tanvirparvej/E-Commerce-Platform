package com.ecommerce.cart.application.command;

import com.ecommerce.cart.api.dto.CartMapper;
import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.domain.exception.CartItemNotFoundException;
import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.repository.CartRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Handles removing a single SKU from a shopping cart.
 */
@Service
public class RemoveCartItemCommandHandler {

    private final CartRepository cartRepository;

    public RemoveCartItemCommandHandler(CartRepository cartRepository) {
        this.cartRepository = cartRepository;
    }

    public CartResponse handle(RemoveCartItemCommand command) {
        String normalizedSku = command.sku().trim();
        Cart cart = cartRepository.findByOwner(command.owner())
                .orElseThrow(() -> new CartItemNotFoundException(normalizedSku));

        cart.removeItem(normalizedSku, Instant.now());
        if (cart.isEmpty()) {
            cartRepository.deleteByOwner(command.owner());
        } else {
            cartRepository.save(command.owner(), cart);
        }
        return CartMapper.toResponse(cart);
    }
}
