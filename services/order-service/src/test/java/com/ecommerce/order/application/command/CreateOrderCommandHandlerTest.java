package com.ecommerce.order.application.command;

import com.ecommerce.common.exception.BusinessRuleException;
import com.ecommerce.common.exception.ConflictException;
import com.ecommerce.order.api.dto.CreateOrderRequest;
import com.ecommerce.order.api.dto.OrderItemRequest;
import com.ecommerce.order.api.dto.OrderResponse;
import com.ecommerce.order.api.dto.ShippingAddressDto;
import com.ecommerce.order.application.projection.OrderSummaryProjectionUpdater;
import com.ecommerce.order.application.saga.OrderSagaOrchestrator;
import com.ecommerce.order.domain.exception.MissingIdempotencyKeyException;
import com.ecommerce.order.domain.model.Order;
import com.ecommerce.order.domain.model.OrderItem;
import com.ecommerce.order.domain.model.OrderStatus;
import com.ecommerce.order.domain.repository.OrderWriteRepository;
import com.ecommerce.order.infrastructure.cache.OrderIdempotencyCache;
import com.ecommerce.order.infrastructure.client.CatalogClient;
import com.ecommerce.order.infrastructure.client.SkuSnapshotResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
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
class CreateOrderCommandHandlerTest {

    @Mock
    private OrderWriteRepository orderWriteRepository;

    @Mock
    private CatalogClient catalogClient;

    @Mock
    private OrderIdempotencyCache idempotencyCache;

    @Mock
    private OrderSummaryProjectionUpdater projectionUpdater;

    @Mock
    private OrderSagaOrchestrator sagaOrchestrator;

    private CreateOrderCommandHandler handler;

    private static final UUID USER_ID = UUID.randomUUID();
    private static final ShippingAddressDto ADDRESS = new ShippingAddressDto(
            "Jane Doe", "123 Market St", null, "Austin", "TX", "78701", "US", "555-0100"
    );

    @BeforeEach
    void setUp() {
        handler = new CreateOrderCommandHandler(
                orderWriteRepository,
                catalogClient,
                idempotencyCache,
                projectionUpdater,
                sagaOrchestrator,
                new ObjectMapper().findAndRegisterModules()
        );
    }

    @Test
    void createsOrderWithAuthoritativeServerSidePricesAndStartsSaga() {
        CreateOrderRequest request = new CreateOrderRequest(
                List.of(
                        new OrderItemRequest("SKU-LAPTOP", 1),
                        new OrderItemRequest("SKU-MOUSE", 2),
                        new OrderItemRequest("SKU-MOUSE", 1)
                ),
                ADDRESS,
                "USD"
        );

        when(idempotencyCache.get(USER_ID, "idem-1")).thenReturn(Optional.empty());
        when(orderWriteRepository.findByIdempotencyKey("idem-1")).thenReturn(Optional.empty());
        when(catalogClient.fetchSkusBatch(List.of("SKU-LAPTOP", "SKU-MOUSE"))).thenReturn(List.of(
                new SkuSnapshotResponse(UUID.randomUUID(), UUID.randomUUID(), "SKU-LAPTOP", "Pro Laptop", "pro-laptop", 129900L, "USD", "https://img/laptop.png", true),
                new SkuSnapshotResponse(UUID.randomUUID(), UUID.randomUUID(), "SKU-MOUSE", "Wireless Mouse", "wireless-mouse", 4900L, "USD", "https://img/mouse.png", true)
        ));
        when(orderWriteRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = handler.handle(new CreateOrderCommand(USER_ID, "idem-1", request));

        assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.userId()).isEqualTo(USER_ID);
        assertThat(response.currency()).isEqualTo("USD");
        assertThat(response.subtotalCents()).isEqualTo(129900L + (3 * 4900L));
        assertThat(response.totalCents()).isEqualTo(144600L);
        assertThat(response.items()).hasSize(2);
        assertThat(response.items().get(1).quantity()).isEqualTo(3);
        assertThat(response.items().get(1).lineTotalCents()).isEqualTo(14700L);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderWriteRepository).save(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();
        assertThat(savedOrder.getIdempotencyKey()).isEqualTo("idem-1");
        assertThat(savedOrder.getTotalItemQuantity()).isEqualTo(4);

        verify(projectionUpdater).onOrderCreated(savedOrder, "https://img/laptop.png");
        verify(sagaOrchestrator).startOrderSaga(eq(savedOrder), any());
        verify(idempotencyCache).put(USER_ID, "idem-1", response);
    }

    @Test
    void returnsCachedOrderResponseOnRedisIdempotencyReplay() {
        OrderResponse cachedResponse = new OrderResponse(
                UUID.randomUUID(), "ORD-20261128-ABCD1234", USER_ID, OrderStatus.PENDING,
                5000L, 0L, 0L, 0L, 5000L, "USD", List.of(), Instant.now()
        );
        when(idempotencyCache.get(USER_ID, "idem-replay")).thenReturn(Optional.of(cachedResponse));

        CreateOrderRequest request = new CreateOrderRequest(
                List.of(new OrderItemRequest("SKU-1", 1)),
                ADDRESS,
                "USD"
        );
        OrderResponse result = handler.handle(new CreateOrderCommand(USER_ID, "idem-replay", request));

        assertThat(result).isEqualTo(cachedResponse);
        verifyNoInteractions(catalogClient, orderWriteRepository, projectionUpdater, sagaOrchestrator);
    }

    @Test
    void returnsExistingDbOrderOnRedisMissWithoutCreatingDuplicateOrderOrSaga() {
        Order existing = Order.create(
                UUID.randomUUID(), "ORD-20261128-11223344", USER_ID,
                4900L, 0L, 0L, 0L, "USD", "{}", "idem-db"
        );
        existing.addItem(OrderItem.create("SKU-MOUSE", "Wireless Mouse", 4900L, 1));

        when(idempotencyCache.get(USER_ID, "idem-db")).thenReturn(Optional.empty());
        when(orderWriteRepository.findByIdempotencyKey("idem-db")).thenReturn(Optional.of(existing));

        CreateOrderRequest request = new CreateOrderRequest(
                List.of(new OrderItemRequest("SKU-MOUSE", 1)),
                ADDRESS,
                "USD"
        );
        OrderResponse result = handler.handle(new CreateOrderCommand(USER_ID, "idem-db", request));

        assertThat(result.orderId()).isEqualTo(existing.getId());
        assertThat(result.totalCents()).isEqualTo(4900L);
        verify(orderWriteRepository, never()).save(any());
        verifyNoInteractions(catalogClient, projectionUpdater, sagaOrchestrator);
        verify(idempotencyCache).put(eq(USER_ID), eq("idem-db"), any(OrderResponse.class));
    }

    @Test
    void throwsConflictWhenAnotherUserReusesIdempotencyKeyInDb() {
        Order otherUserOrder = Order.create(
                UUID.randomUUID(), "ORD-20261128-99999999", UUID.randomUUID(),
                4900L, 0L, 0L, 0L, "USD", "{}", "shared-key"
        );
        when(idempotencyCache.get(USER_ID, "shared-key")).thenReturn(Optional.empty());
        when(orderWriteRepository.findByIdempotencyKey("shared-key")).thenReturn(Optional.of(otherUserOrder));

        CreateOrderRequest request = new CreateOrderRequest(
                List.of(new OrderItemRequest("SKU-MOUSE", 1)),
                ADDRESS,
                "USD"
        );

        assertThatThrownBy(() -> handler.handle(new CreateOrderCommand(USER_ID, "shared-key", request)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void rejectsMissingIdempotencyKey() {
        CreateOrderRequest request = new CreateOrderRequest(
                List.of(new OrderItemRequest("SKU-1", 1)),
                ADDRESS,
                "USD"
        );

        assertThatThrownBy(() -> handler.handle(new CreateOrderCommand(USER_ID, "   ", request)))
                .isInstanceOf(MissingIdempotencyKeyException.class);
    }

    @Test
    void rejectsInactiveSkuFromCatalog() {
        CreateOrderRequest request = new CreateOrderRequest(
                List.of(new OrderItemRequest("SKU-OLD", 1)),
                ADDRESS,
                "USD"
        );
        when(idempotencyCache.get(USER_ID, "idem-inactive")).thenReturn(Optional.empty());
        when(orderWriteRepository.findByIdempotencyKey("idem-inactive")).thenReturn(Optional.empty());
        when(catalogClient.fetchSkusBatch(List.of("SKU-OLD"))).thenReturn(List.of(
                new SkuSnapshotResponse(UUID.randomUUID(), UUID.randomUUID(), "SKU-OLD", "Old Item", "old-item", 1000L, "USD", null, false)
        ));

        assertThatThrownBy(() -> handler.handle(new CreateOrderCommand(USER_ID, "idem-inactive", request)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("inactive");
    }
}
