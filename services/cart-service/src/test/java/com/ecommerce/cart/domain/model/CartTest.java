package com.ecommerce.cart.domain.model;

import com.ecommerce.cart.domain.exception.CartItemNotFoundException;
import com.ecommerce.common.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CartTest {

    @Test
    void cartOwnerBuildsRedisKeysAndTtls() {
        UUID userId = UUID.randomUUID();
        CartOwner userOwner = CartOwner.user(userId);
        CartOwner guestOwner = CartOwner.guest("  guest-abc-123  ");

        assertThat(userOwner.redisKey()).isEqualTo("cart:user:" + userId);
        assertThat(userOwner.ttl()).isEqualTo(Duration.ofDays(30));

        assertThat(guestOwner.id()).isEqualTo("guest-abc-123");
        assertThat(guestOwner.redisKey()).isEqualTo("cart:guest:guest-abc-123");
        assertThat(guestOwner.ttl()).isEqualTo(Duration.ofDays(7));

        assertThatThrownBy(() -> CartOwner.guest("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void addOrIncrementItemAddsAndIncrementsWithUpdatedTotals() {
        Cart cart = Cart.empty(CartOwner.guest("guest-1"));
        UUID productId = UUID.randomUUID();
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");
        Instant t2 = Instant.parse("2026-11-28T10:05:00Z");

        cart.addOrIncrementItem("SKU-1", productId, "Keyboard", 4500L, "usd", "img1", 2, t1);
        cart.addOrIncrementItem("SKU-1", productId, "Keyboard Pro", 5000L, "USD", "img2", 3, t2);

        assertThat(cart.getItems()).hasSize(1);
        CartItem item = cart.getItems().getFirst();
        assertThat(item.quantity()).isEqualTo(5);
        assertThat(item.unitPriceCents()).isEqualTo(5000L);
        assertThat(item.productName()).isEqualTo("Keyboard Pro");
        assertThat(item.addedAt()).isEqualTo(t1);
        assertThat(cart.totalQuantity()).isEqualTo(5);
        assertThat(cart.subtotalCents()).isEqualTo(25000L);
        assertThat(cart.resolvedCurrency()).isEqualTo("USD");
        assertThat(cart.getUpdatedAt()).isEqualTo(t2);
    }

    @Test
    void addItemRejectsMixedCurrenciesAndNonPositiveQuantity() {
        Cart cart = Cart.empty(CartOwner.user(UUID.randomUUID()));
        Instant now = Instant.now();
        UUID productId = UUID.randomUUID();

        cart.addOrIncrementItem("SKU-USD", productId, "Item", 1000L, "USD", null, 1, now);

        assertThatThrownBy(() -> cart.addOrIncrementItem("SKU-EUR", productId, "Item 2", 1000L, "EUR", null, 1, now))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Cannot mix currency EUR")
                .satisfies(ex -> assertThat(((BusinessRuleException) ex).getErrorCode()).isEqualTo("CURRENCY_MISMATCH"));

        assertThatThrownBy(() -> cart.addOrIncrementItem("SKU-USD", productId, "Item", 1000L, "USD", null, 0, now))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(ex -> assertThat(((BusinessRuleException) ex).getErrorCode()).isEqualTo("INVALID_QUANTITY"));
    }

    @Test
    void updateAndRemoveItemModifyCartAndThrowWhenMissing() {
        Cart cart = Cart.empty(CartOwner.user(UUID.randomUUID()));
        UUID productId = UUID.randomUUID();
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");
        Instant t2 = Instant.parse("2026-11-28T10:10:00Z");

        cart.addOrIncrementItem("SKU-1", productId, "Mouse", 2500L, "USD", null, 1, t1);
        cart.updateItemQuantity("SKU-1", productId, "Mouse v2", 2900L, "USD", "img", 4, t2);

        assertThat(cart.getItems().getFirst().quantity()).isEqualTo(4);
        assertThat(cart.subtotalCents()).isEqualTo(11600L);

        assertThatThrownBy(() -> cart.updateItemQuantity("SKU-MISSING", productId, "X", 100L, "USD", null, 1, t2))
                .isInstanceOf(CartItemNotFoundException.class);

        cart.removeItem("SKU-1", t2);
        assertThat(cart.isEmpty()).isTrue();

        assertThatThrownBy(() -> cart.removeItem("SKU-1", t2))
                .isInstanceOf(CartItemNotFoundException.class);
    }

    @Test
    void mergeFromCombinesOverlappingSkusAndRetainsEarliestAddedAt() {
        UUID userId = UUID.randomUUID();
        UUID product1 = UUID.randomUUID();
        UUID product2 = UUID.randomUUID();
        Instant earlier = Instant.parse("2026-11-28T09:00:00Z");
        Instant later = Instant.parse("2026-11-28T10:00:00Z");
        Instant mergeTime = Instant.parse("2026-11-28T11:00:00Z");

        Cart userCart = Cart.empty(CartOwner.user(userId));
        userCart.addOrIncrementItem("SKU-1", product1, "Keyboard", 5000L, "USD", null, 2, later);

        Cart guestCart = Cart.empty(CartOwner.guest("guest-99"));
        guestCart.addOrIncrementItem("SKU-1", product1, "Keyboard", 5000L, "USD", null, 3, earlier);
        guestCart.addOrIncrementItem("SKU-2", product2, "Mouse", 2000L, "USD", null, 1, later);

        userCart.mergeFrom(guestCart, mergeTime);

        assertThat(userCart.getItems()).hasSize(2);
        assertThat(userCart.totalQuantity()).isEqualTo(6);
        assertThat(userCart.subtotalCents()).isEqualTo(27000L);
        assertThat(userCart.getItems().getFirst().addedAt()).isEqualTo(earlier);
        assertThat(userCart.getUpdatedAt()).isEqualTo(mergeTime);
    }

    @Test
    void mergeFromRejectsCurrencyMismatch() {
        Cart userCart = Cart.empty(CartOwner.user(UUID.randomUUID()));
        userCart.addOrIncrementItem("SKU-1", UUID.randomUUID(), "A", 1000L, "USD", null, 1, Instant.now());

        Cart guestCart = Cart.empty(CartOwner.guest("guest-1"));
        guestCart.addOrIncrementItem("SKU-2", UUID.randomUUID(), "B", 1000L, "EUR", null, 1, Instant.now());

        assertThatThrownBy(() -> userCart.mergeFrom(guestCart, Instant.now()))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(ex -> assertThat(((BusinessRuleException) ex).getErrorCode()).isEqualTo("CURRENCY_MISMATCH"));
    }
}
