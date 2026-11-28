package com.ecommerce.cart.application.command;

import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.domain.exception.CartItemNotFoundException;
import com.ecommerce.cart.domain.exception.InactiveSkuException;
import com.ecommerce.cart.domain.exception.SkuNotFoundException;
import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.model.CartOwner;
import com.ecommerce.cart.domain.repository.CartRepository;
import com.ecommerce.cart.infrastructure.client.CatalogClient;
import com.ecommerce.cart.infrastructure.client.SkuSnapshotResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartCommandHandlersTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CatalogClient catalogClient;

    private AddCartItemCommandHandler addHandler;
    private UpdateCartItemCommandHandler updateHandler;
    private RemoveCartItemCommandHandler removeHandler;
    private ClearCartCommandHandler clearHandler;
    private MergeCartCommandHandler mergeHandler;

    @BeforeEach
    void setUp() {
        addHandler = new AddCartItemCommandHandler(cartRepository, catalogClient);
        updateHandler = new UpdateCartItemCommandHandler(cartRepository, catalogClient);
        removeHandler = new RemoveCartItemCommandHandler(cartRepository);
        clearHandler = new ClearCartCommandHandler(cartRepository);
        mergeHandler = new MergeCartCommandHandler(cartRepository);
    }

    @Test
    void addItemCreatesGuestCartAfterValidatingActiveSku() {
        CartOwner guest = CartOwner.guest("guest-token-1");
        UUID productId = UUID.randomUUID();
        SkuSnapshotResponse snapshot = new SkuSnapshotResponse(
                productId, UUID.randomUUID(), "SKU-1", "Wireless Mouse", "wireless-mouse",
                3500L, "USD", "https://cdn.example.com/mouse.png", true
        );
        when(catalogClient.getActiveSku("SKU-1")).thenReturn(snapshot);
        when(cartRepository.findByOwner(guest)).thenReturn(Optional.empty());

        CartResponse response = addHandler.handle(new AddCartItemCommand(guest, "  SKU-1  ", 2));

        assertThat(response.ownerId()).isEqualTo("guest-token-1");
        assertThat(response.ownerType()).isEqualTo("GUEST");
        assertThat(response.itemCount()).isEqualTo(1);
        assertThat(response.totalQuantity()).isEqualTo(2);
        assertThat(response.subtotalCents()).isEqualTo(7000L);
        verify(cartRepository).save(eq(guest), any(Cart.class));
    }

    @Test
    void addItemIncrementsExistingUserCartItem() {
        UUID userId = UUID.randomUUID();
        CartOwner user = CartOwner.user(userId);
        UUID productId = UUID.randomUUID();
        Cart existingCart = Cart.empty(user);
        existingCart.addOrIncrementItem("SKU-1", productId, "Old Name", 3000L, "USD", null, 1, Instant.now());

        SkuSnapshotResponse snapshot = new SkuSnapshotResponse(
                productId, UUID.randomUUID(), "SKU-1", "New Name", "new-name",
                3200L, "USD", "img", true
        );
        when(catalogClient.getActiveSku("SKU-1")).thenReturn(snapshot);
        when(cartRepository.findByOwner(user)).thenReturn(Optional.of(existingCart));

        CartResponse response = addHandler.handle(new AddCartItemCommand(user, "SKU-1", 3));

        assertThat(response.ownerType()).isEqualTo("USER");
        assertThat(response.totalQuantity()).isEqualTo(4);
        assertThat(response.subtotalCents()).isEqualTo(12800L);
        assertThat(response.items().getFirst().productName()).isEqualTo("New Name");
        verify(cartRepository).save(user, existingCart);
    }

    @Test
    void addItemDoesNotPersistWhenSkuNotFoundOrInactive() {
        CartOwner guest = CartOwner.guest("guest-2");
        when(catalogClient.getActiveSku("MISSING")).thenThrow(new SkuNotFoundException("MISSING"));
        when(catalogClient.getActiveSku("INACTIVE")).thenThrow(new InactiveSkuException("INACTIVE"));

        assertThatThrownBy(() -> addHandler.handle(new AddCartItemCommand(guest, "MISSING", 1)))
                .isInstanceOf(SkuNotFoundException.class);
        assertThatThrownBy(() -> addHandler.handle(new AddCartItemCommand(guest, "INACTIVE", 1)))
                .isInstanceOf(InactiveSkuException.class);

        verify(cartRepository, never()).save(any(), any());
    }

    @Test
    void updateItemRefreshesCatalogMetadataAndSaves() {
        CartOwner user = CartOwner.user(UUID.randomUUID());
        UUID productId = UUID.randomUUID();
        Cart cart = Cart.empty(user);
        cart.addOrIncrementItem("SKU-1", productId, "Keyboard", 5000L, "USD", null, 1, Instant.now());

        when(cartRepository.findByOwner(user)).thenReturn(Optional.of(cart));
        when(catalogClient.getActiveSku("SKU-1")).thenReturn(new SkuSnapshotResponse(
                productId, UUID.randomUUID(), "SKU-1", "Keyboard RGB", "keyboard-rgb",
                5500L, "USD", "img-rgb", true
        ));

        CartResponse response = updateHandler.handle(new UpdateCartItemCommand(user, "SKU-1", 3));

        assertThat(response.totalQuantity()).isEqualTo(3);
        assertThat(response.subtotalCents()).isEqualTo(16500L);
        assertThat(response.items().getFirst().productName()).isEqualTo("Keyboard RGB");
        verify(cartRepository).save(user, cart);
    }

    @Test
    void updateItemThrowsWhenCartOrSkuMissingWithoutCallingCatalog() {
        CartOwner guest = CartOwner.guest("guest-3");
        when(cartRepository.findByOwner(guest)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> updateHandler.handle(new UpdateCartItemCommand(guest, "SKU-1", 2)))
                .isInstanceOf(CartItemNotFoundException.class);

        verifyNoInteractions(catalogClient);
    }

    @Test
    void removeItemSavesNonEmptyCartAndDeletesWhenLastItemRemoved() {
        CartOwner guest = CartOwner.guest("guest-4");
        Cart cart = Cart.empty(guest);
        cart.addOrIncrementItem("SKU-1", UUID.randomUUID(), "Item 1", 1000L, "USD", null, 1, Instant.now());
        cart.addOrIncrementItem("SKU-2", UUID.randomUUID(), "Item 2", 2000L, "USD", null, 1, Instant.now());

        when(cartRepository.findByOwner(guest)).thenReturn(Optional.of(cart));

        CartResponse afterFirstRemoval = removeHandler.handle(new RemoveCartItemCommand(guest, "SKU-1"));
        assertThat(afterFirstRemoval.itemCount()).isEqualTo(1);
        verify(cartRepository).save(guest, cart);
        verify(cartRepository, never()).deleteByOwner(guest);

        CartResponse afterSecondRemoval = removeHandler.handle(new RemoveCartItemCommand(guest, "SKU-2"));
        assertThat(afterSecondRemoval.itemCount()).isZero();
        verify(cartRepository).deleteByOwner(guest);
    }

    @Test
    void clearCartDeletesRedisEntryAndReturnsEmptyResponse() {
        CartOwner user = CartOwner.user(UUID.randomUUID());

        CartResponse response = clearHandler.handle(new ClearCartCommand(user));

        assertThat(response.ownerId()).isEqualTo(user.id());
        assertThat(response.items()).isEmpty();
        assertThat(response.subtotalCents()).isZero();
        verify(cartRepository).deleteByOwner(user);
    }

    @Test
    void mergeCartCombinesGuestIntoUserCartAndDeletesGuestCart() {
        UUID userId = UUID.randomUUID();
        CartOwner userOwner = CartOwner.user(userId);
        CartOwner guestOwner = CartOwner.guest("guest-merge");

        UUID productId = UUID.randomUUID();
        Cart userCart = Cart.empty(userOwner);
        userCart.addOrIncrementItem("SKU-1", productId, "Headphones", 10000L, "USD", null, 1, Instant.now());

        Cart guestCart = Cart.empty(guestOwner);
        guestCart.addOrIncrementItem("SKU-1", productId, "Headphones", 10000L, "USD", null, 2, Instant.now());
        guestCart.addOrIncrementItem("SKU-2", UUID.randomUUID(), "Case", 1500L, "USD", null, 1, Instant.now());

        when(cartRepository.findByOwner(userOwner)).thenReturn(Optional.of(userCart));
        when(cartRepository.findByOwner(guestOwner)).thenReturn(Optional.of(guestCart));

        CartResponse response = mergeHandler.handle(new MergeCartCommand(userId, "guest-merge"));

        assertThat(response.ownerId()).isEqualTo(userId.toString());
        assertThat(response.ownerType()).isEqualTo("USER");
        assertThat(response.itemCount()).isEqualTo(2);
        assertThat(response.totalQuantity()).isEqualTo(4);
        assertThat(response.subtotalCents()).isEqualTo(31500L);

        ArgumentCaptor<Cart> savedCartCaptor = ArgumentCaptor.forClass(Cart.class);
        verify(cartRepository).save(eq(userOwner), savedCartCaptor.capture());
        assertThat(savedCartCaptor.getValue().totalQuantity()).isEqualTo(4);
        verify(cartRepository).deleteByOwner(guestOwner);
    }

    @Test
    void mergeCartCleansUpEmptyGuestCartWithoutRewritingUserCart() {
        UUID userId = UUID.randomUUID();
        CartOwner userOwner = CartOwner.user(userId);
        CartOwner guestOwner = CartOwner.guest("empty-guest");

        Cart userCart = Cart.empty(userOwner);
        userCart.addOrIncrementItem("SKU-1", UUID.randomUUID(), "Cable", 1200L, "USD", null, 1, Instant.now());

        when(cartRepository.findByOwner(userOwner)).thenReturn(Optional.of(userCart));
        when(cartRepository.findByOwner(guestOwner)).thenReturn(Optional.of(Cart.empty(guestOwner)));

        CartResponse response = mergeHandler.handle(new MergeCartCommand(userId, "empty-guest"));

        assertThat(response.totalQuantity()).isEqualTo(1);
        verify(cartRepository, never()).save(any(), any());
        verify(cartRepository).deleteByOwner(guestOwner);
    }
}
