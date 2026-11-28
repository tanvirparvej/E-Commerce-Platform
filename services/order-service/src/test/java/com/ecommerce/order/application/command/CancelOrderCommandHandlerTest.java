package com.ecommerce.order.application.command;

import com.ecommerce.common.exception.BusinessRuleException;
import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.order.api.dto.OrderResponse;
import com.ecommerce.order.application.projection.OrderSummaryProjectionUpdater;
import com.ecommerce.order.application.saga.OrderSagaOrchestrator;
import com.ecommerce.order.domain.model.Order;
import com.ecommerce.order.domain.model.OrderItem;
import com.ecommerce.order.domain.model.OrderStatus;
import com.ecommerce.order.domain.repository.OrderWriteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CancelOrderCommandHandlerTest {

    @Mock
    private OrderWriteRepository orderWriteRepository;

    @Mock
    private OrderSummaryProjectionUpdater projectionUpdater;

    @Mock
    private OrderSagaOrchestrator sagaOrchestrator;

    private CancelOrderCommandHandler handler;

    @BeforeEach
    void setUp() {
        handler = new CancelOrderCommandHandler(orderWriteRepository, projectionUpdater, sagaOrchestrator);
    }

    @Test
    void cancelsConfirmedOrderAndTriggersSagaCompensation() {
        UUID userId = UUID.randomUUID();
        Order order = createOrder(userId);
        order.markInventoryReserved();
        order.markConfirmed();

        when(orderWriteRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));
        when(orderWriteRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = handler.handle(
                new CancelOrderCommand(order.getId(), userId, false, "Changed my mind")
        );

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(projectionUpdater).onStatusUpdated(order);
        verify(sagaOrchestrator).compensateOnUserCancellation(
                eq(order), eq(OrderStatus.CONFIRMED), eq("Changed my mind"), any()
        );
    }

    @Test
    void rejectsCancellationOnceShipped() {
        UUID userId = UUID.randomUUID();
        Order order = createOrder(userId);
        order.markInventoryReserved();
        order.markConfirmed();
        order.markShipped();

        when(orderWriteRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> handler.handle(new CancelOrderCommand(order.getId(), userId, false, "Too late")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("SHIPPED");
        verifyNoInteractions(projectionUpdater, sagaOrchestrator);
    }

    @Test
    void rejectsCancellationByNonOwnerNonAdmin() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUser = UUID.randomUUID();
        Order order = createOrder(ownerId);

        when(orderWriteRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> handler.handle(new CancelOrderCommand(order.getId(), otherUser, false, "Nope")))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(projectionUpdater, sagaOrchestrator);
    }

    @Test
    void allowsAdminToCancelOrder() {
        UUID ownerId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Order order = createOrder(ownerId);

        when(orderWriteRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));
        when(orderWriteRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = handler.handle(
                new CancelOrderCommand(order.getId(), adminId, true, "Admin cancellation")
        );

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(sagaOrchestrator).compensateOnUserCancellation(
                eq(order), eq(OrderStatus.PENDING), eq("Admin cancellation"), any()
        );
    }

    private Order createOrder(UUID userId) {
        Order order = Order.create(
                UUID.randomUUID(), "ORD-20261128-0001", userId,
                5000L, 0L, 0L, 0L, "USD", "{}", "idem-" + UUID.randomUUID()
        );
        order.addItem(OrderItem.create("SKU-1", "Widget", 5000L, 1));
        return order;
    }
}
