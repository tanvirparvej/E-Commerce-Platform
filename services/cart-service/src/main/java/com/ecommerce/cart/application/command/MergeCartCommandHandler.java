package com.ecommerce.cart.application.command;

import com.ecommerce.cart.api.dto.CartMapper;
import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.model.CartOwner;
import com.ecommerce.cart.domain.repository.CartRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

/**
 * Merges a guest cart into an authenticated user cart and removes the guest cart.
 */
@Service
public class MergeCartCommandHandler {

    private final CartRepository cartRepository;

    public MergeCartCommandHandler(CartRepository cartRepository) {
        this.cartRepository = cartRepository;
    }

    public CartResponse handle(MergeCartCommand command) {
        CartOwner userOwner = CartOwner.user(command.userId());
        CartOwner guestOwner = CartOwner.guest(command.guestToken());

        Cart userCart = cartRepository.findByOwner(userOwner)
                .orElseGet(() -> Cart.empty(userOwner));
        Optional<Cart> guestCartOpt = cartRepository.findByOwner(guestOwner);

        if (guestCartOpt.isPresent() && !guestCartOpt.get().isEmpty()) {
            userCart.mergeFrom(guestCartOpt.get(), Instant.now());
            cartRepository.save(userOwner, userCart);
            cartRepository.deleteByOwner(guestOwner);
        } else if (guestCartOpt.isPresent()) {
            cartRepository.deleteByOwner(guestOwner);
        }

        return CartMapper.toResponse(userCart);
    }
}
