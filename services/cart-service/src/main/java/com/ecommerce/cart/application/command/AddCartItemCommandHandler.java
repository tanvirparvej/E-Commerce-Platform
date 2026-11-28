package com.ecommerce.cart.application.command;

import com.ecommerce.cart.api.dto.CartMapper;
import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.repository.CartRepository;
import com.ecommerce.cart.infrastructure.client.CatalogClient;
import com.ecommerce.cart.infrastructure.client.SkuSnapshotResponse;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Handles adding items to a user or guest cart after validating the SKU with catalog-service.
 */
@Service
public class AddCartItemCommandHandler {

    private final CartRepository cartRepository;
    private final CatalogClient catalogClient;

    public AddCartItemCommandHandler(CartRepository cartRepository, CatalogClient catalogClient) {
        this.cartRepository = cartRepository;
        this.catalogClient = catalogClient;
    }

    public CartResponse handle(AddCartItemCommand command) {
        String normalizedSku = command.sku().trim();
        SkuSnapshotResponse skuSnapshot = catalogClient.getActiveSku(normalizedSku);

        Cart cart = cartRepository.findByOwner(command.owner())
                .orElseGet(() -> Cart.empty(command.owner()));

        cart.addOrIncrementItem(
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
