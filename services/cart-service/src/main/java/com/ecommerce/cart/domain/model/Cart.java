package com.ecommerce.cart.domain.model;

import com.ecommerce.cart.domain.exception.CartItemNotFoundException;
import com.ecommerce.common.exception.BusinessRuleException;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Shopping cart aggregate stored as JSON in Redis.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Cart {

    private String ownerId;
    private CartOwnerType ownerType;
    private List<CartItem> items;
    private Instant updatedAt;

    public Cart() {
        this.items = new ArrayList<>();
        this.updatedAt = Instant.now();
    }

    public Cart(String ownerId, CartOwnerType ownerType, List<CartItem> items, Instant updatedAt) {
        this.ownerId = ownerId;
        this.ownerType = ownerType;
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
        this.updatedAt = updatedAt == null ? Instant.now() : updatedAt;
    }

    public static Cart empty(CartOwner owner) {
        Objects.requireNonNull(owner, "CartOwner must not be null");
        return new Cart(owner.id(), owner.type(), new ArrayList<>(), Instant.now());
    }

    public void addOrIncrementItem(
            String sku,
            UUID productId,
            String productName,
            long unitPriceCents,
            String currency,
            String imageUrl,
            int quantity,
            Instant now
    ) {
        validatePositiveQuantity(quantity);
        String resolvedCurrency = normalizeCurrency(currency);
        validateCurrencyCompatibility(resolvedCurrency);

        int index = findItemIndex(sku);
        if (index >= 0) {
            CartItem existing = items.get(index);
            int updatedQty = Math.addExact(existing.quantity(), quantity);
            items.set(index, new CartItem(
                    sku,
                    productId,
                    productName,
                    unitPriceCents,
                    resolvedCurrency,
                    updatedQty,
                    imageUrl,
                    existing.addedAt()
            ));
        } else {
            items.add(new CartItem(
                    sku,
                    productId,
                    productName,
                    unitPriceCents,
                    resolvedCurrency,
                    quantity,
                    imageUrl,
                    now
            ));
        }
        this.updatedAt = now;
    }

    public void updateItemQuantity(
            String sku,
            UUID productId,
            String productName,
            long unitPriceCents,
            String currency,
            String imageUrl,
            int quantity,
            Instant now
    ) {
        validatePositiveQuantity(quantity);
        int index = findItemIndex(sku);
        if (index < 0) {
            throw new CartItemNotFoundException(sku);
        }
        String resolvedCurrency = normalizeCurrency(currency);
        validateCurrencyCompatibilityForUpdate(sku, resolvedCurrency);
        CartItem existing = items.get(index);
        items.set(index, new CartItem(
                sku,
                productId,
                productName,
                unitPriceCents,
                resolvedCurrency,
                quantity,
                imageUrl,
                existing.addedAt()
        ));
        this.updatedAt = now;
    }

    public void removeItem(String sku, Instant now) {
        int index = findItemIndex(sku);
        if (index < 0) {
            throw new CartItemNotFoundException(sku);
        }
        items.remove(index);
        this.updatedAt = now;
    }

    public void mergeFrom(Cart guestCart, Instant now) {
        if (guestCart == null || guestCart.isEmpty()) {
            return;
        }
        Map<String, CartItem> mergedBySku = new LinkedHashMap<>();
        for (CartItem item : this.items) {
            mergedBySku.put(item.sku(), item);
        }
        for (CartItem guestItem : guestCart.getItems()) {
            validateCurrencyCompatibilityForMap(mergedBySku, guestItem.currency());
            CartItem existing = mergedBySku.get(guestItem.sku());
            if (existing != null) {
                int combinedQty = Math.addExact(existing.quantity(), guestItem.quantity());
                Instant earliestAdded = existing.addedAt().isBefore(guestItem.addedAt())
                        ? existing.addedAt()
                        : guestItem.addedAt();
                mergedBySku.put(guestItem.sku(), new CartItem(
                        existing.sku(),
                        existing.productId(),
                        existing.productName(),
                        existing.unitPriceCents(),
                        existing.currency(),
                        combinedQty,
                        existing.imageUrl(),
                        earliestAdded
                ));
            } else {
                mergedBySku.put(guestItem.sku(), guestItem);
            }
        }
        this.items = new ArrayList<>(mergedBySku.values());
        this.updatedAt = now;
    }

    @JsonIgnore
    public boolean isEmpty() {
        return items == null || items.isEmpty();
    }

    public int totalQuantity() {
        int total = 0;
        for (CartItem item : items) {
            total += item.quantity();
        }
        return total;
    }

    public long subtotalCents() {
        long subtotal = 0L;
        for (CartItem item : items) {
            subtotal = Math.addExact(subtotal, item.lineTotalCents());
        }
        return subtotal;
    }

    public String resolvedCurrency() {
        if (items == null || items.isEmpty()) {
            return "USD";
        }
        return items.get(0).currency();
    }

    private int findItemIndex(String sku) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).sku().equals(sku)) {
                return i;
            }
        }
        return -1;
    }

    private void validatePositiveQuantity(int quantity) {
        if (quantity < 1) {
            throw new BusinessRuleException("INVALID_QUANTITY", "Quantity must be at least 1");
        }
    }

    private void validateCurrencyCompatibility(String incomingCurrency) {
        if (!items.isEmpty() && !items.get(0).currency().equalsIgnoreCase(incomingCurrency)) {
            throw new BusinessRuleException(
                    "CURRENCY_MISMATCH",
                    "Cannot mix currency " + incomingCurrency + " with existing cart currency " + items.get(0).currency()
            );
        }
    }

    private void validateCurrencyCompatibilityForUpdate(String sku, String incomingCurrency) {
        for (CartItem item : items) {
            if (!item.sku().equals(sku) && !item.currency().equalsIgnoreCase(incomingCurrency)) {
                throw new BusinessRuleException(
                        "CURRENCY_MISMATCH",
                        "Cannot mix currency " + incomingCurrency + " with existing cart currency " + item.currency()
                );
            }
        }
    }

    private void validateCurrencyCompatibilityForMap(Map<String, CartItem> existingMap, String incomingCurrency) {
        if (!existingMap.isEmpty()) {
            String cartCurrency = existingMap.values().iterator().next().currency();
            if (!cartCurrency.equalsIgnoreCase(incomingCurrency)) {
                throw new BusinessRuleException(
                        "CURRENCY_MISMATCH",
                        "Cannot merge currency " + incomingCurrency + " into cart with currency " + cartCurrency
                );
            }
        }
    }

    private String normalizeCurrency(String currency) {
        return (currency == null || currency.isBlank()) ? "USD" : currency.trim().toUpperCase();
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }

    public CartOwnerType getOwnerType() {
        return ownerType;
    }

    public void setOwnerType(CartOwnerType ownerType) {
        this.ownerType = ownerType;
    }

    public List<CartItem> getItems() {
        return items == null ? Collections.emptyList() : Collections.unmodifiableList(items);
    }

    public void setItems(List<CartItem> items) {
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
