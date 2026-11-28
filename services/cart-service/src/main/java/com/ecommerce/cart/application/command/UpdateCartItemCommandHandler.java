package com.ecommerce.cart.application.command;

import com.ecommerce.cart.api.dto.CartMapper;
import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.domain.exception.CartItemNotFoundException;
import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.repository.CartRepository;
import com.ecommerce.cart.infrastructure.client.CatalogClient;
import com.ecommerce.cart.infrastructure.client.SkuSnapshotResponse;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Handles updating item quantity and refreshing catalog snapshot metadata.
 */
@Service
public class UpdateCartItemCommandHandler {

    private final CartRepository cartRepository;
    private final CatalogClient catalogClient;

    public UpdateCartItemCommandHandler(CartRepository cartRepository, CatalogClient catalogClient) {
        this.cartRepository = cartRepository;
        this.catalogClient = catalogClient;
    }

    public CartResponse handle(UpdateCartItemCommand command) {
        String normalizedSku = command.sku().trim();
        Cart cart = cartRepository.findByOwner(command.owner())
                .orElseThrow(() -> new CartItemNotFoundException(normalizedSku));

        boolean itemExists = cart.getItems().stream()
                .anyMatch(item -> item.sku().equals(normalizedSku));
        if (!itemExists) {
            throw new CartItemNotFoundException(normalizedSku);
        }

        SkuSnapshotResponse skuSnapshot = catalogClient.getActiveSku(normalizedSku);
        cart.updateItemQuantity(
                skuSnapshot.sku(),
                skuSnapshot.productId(),
                skuSnapshot.productName(),
                skuSnapshot.priceCents(),
                skuSnapshot.currency(),
                skuSnapshot.imageUrl(),
                command.quantity(),
                Instant.now()
        );

        cartRepository.save(command.owner(), cart);
        return CartMapper.toResponse(cart);
    }
}
