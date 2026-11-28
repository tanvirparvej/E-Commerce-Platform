package com.ecommerce.cart.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable shopping cart line item stored in Redis.
 */
public record CartItem(
        String sku,
        UUID productId,
        String productName,
        long unitPriceCents,
        String currency,
        int quantity,
        String imageUrl,
        Instant addedAt
) {
    public CartItem {
        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("SKU must not be blank");
        }
        Objects.requireNonNull(productId, "productId must not be null");
        if (productName == null || productName.isBlank()) {
            throw new IllegalArgumentException("productName must not be blank");
        }
        if (unitPriceCents < 0) {
            throw new IllegalArgumentException("unitPriceCents must not be negative");
        }
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be at least 1");
        }
        currency = (currency == null || currency.isBlank()) ? "USD" : currency;
        addedAt = (addedAt == null) ? Instant.now() : addedAt;
    }

    public long lineTotalCents() {
        return Math.multiplyExact(unitPriceCents, (long) quantity);
    }

    public CartItem withQuantity(int newQuantity) {
        return new CartItem(sku, productId, productName, unitPriceCents, currency, newQuantity, imageUrl, addedAt);
    }
}
