package com.ecommerce.cart.application.query;

import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.model.CartOwner;
import com.ecommerce.cart.domain.repository.CartRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetCartQueryHandlerTest {

    @Mock
    private CartRepository cartRepository;

    @InjectMocks
    private GetCartQueryHandler handler;

    @Test
    void returnsPersistedCartForAuthenticatedUser() {
        UUID userId = UUID.randomUUID();
        CartOwner owner = CartOwner.user(userId);
        Cart cart = Cart.empty(owner);
        cart.addOrIncrementItem("SKU-1", UUID.randomUUID(), "Monitor", 25000L, "USD", "img", 2, Instant.now());
        when(cartRepository.findByOwner(owner)).thenReturn(Optional.of(cart));

        CartResponse response = handler.handle(new GetCartQuery(owner));

        assertThat(response.ownerId()).isEqualTo(userId.toString());
        assertThat(response.ownerType()).isEqualTo("USER");
        assertThat(response.itemCount()).isEqualTo(1);
        assertThat(response.totalQuantity()).isEqualTo(2);
        assertThat(response.subtotalCents()).isEqualTo(50000L);
        assertThat(response.currency()).isEqualTo("USD");
    }

    @Test
    void returnsEmptyCartViewWhenGuestCartNotYetStored() {
        CartOwner owner = CartOwner.guest("guest-new");
        when(cartRepository.findByOwner(owner)).thenReturn(Optional.empty());

        CartResponse response = handler.handle(new GetCartQuery(owner));

        assertThat(response.ownerId()).isEqualTo("guest-new");
        assertThat(response.ownerType()).isEqualTo("GUEST");
        assertThat(response.items()).isEmpty();
        assertThat(response.itemCount()).isZero();
        assertThat(response.totalQuantity()).isZero();
        assertThat(response.subtotalCents()).isZero();
        assertThat(response.currency()).isEqualTo("USD");
    }
}
