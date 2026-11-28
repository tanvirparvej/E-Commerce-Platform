package com.ecommerce.order.application.saga;

import com.ecommerce.order.application.projection.OrderSummaryProjectionUpdater;
import com.ecommerce.order.domain.model.Order;
import com.ecommerce.order.domain.model.OrderItem;
import com.ecommerce.order.domain.model.OrderOutboxEvent;
import com.ecommerce.order.domain.model.OrderSagaState;
import com.ecommerce.order.domain.model.OrderStatus;
import com.ecommerce.order.domain.model.ProcessedEvent;
import com.ecommerce.order.domain.repository.OrderOutboxRepository;
import com.ecommerce.order.domain.repository.OrderSagaStateRepository;
import com.ecommerce.order.domain.repository.OrderWriteRepository;
import com.ecommerce.order.domain.repository.ProcessedEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderSagaOrchestratorTest {

    @Mock
    private OrderWriteRepository orderWriteRepository;

    @Mock
    private OrderSagaStateRepository sagaStateRepository;

    @Mock
    private OrderOutboxRepository outboxRepository;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    @Mock
    private OrderSummaryProjectionUpdater projectionUpdater;

    private OrderSagaOrchestrator orchestrator;

    @BeforeEach
    void setUp() {
        orchestrator = new OrderSagaOrchestrator(
                orderWriteRepository,
                sagaStateRepository,
                outboxRepository,
                processedEventRepository,
                projectionUpdater,
                new ObjectMapper().findAndRegisterModules()
        );
    }

    @Test
    void startOrderSagaPersistsStateAndEmitsOrderCreatedAndInventoryReserveCmd() {
        Order order = createPendingOrder();

        orchestrator.startOrderSaga(order, "corr-1");

        ArgumentCaptor<OrderSagaState> stateCaptor = ArgumentCaptor.forClass(OrderSagaState.class);
        verify(sagaStateRepository).save(stateCaptor.capture());
        assertThat(stateCaptor.getValue().getCurrentStep()).isEqualTo(OrderSagaStep.INVENTORY_RESERVATION_PENDING);

        ArgumentCaptor<OrderOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OrderOutboxEvent.class);
        verify(outboxRepository, times(2)).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getAllValues())
                .extracting(OrderOutboxEvent::getEventType)
                .containsExactly(OrderSagaOrchestrator.TOPIC_ORDER_CREATED, OrderSagaOrchestrator.TOPIC_INVENTORY_RESERVE_CMD);
    }

    @Test
    void happyPathSagaAdvancesThroughInventoryPaymentAndShippingToDelivered() {
        Order order = createPendingOrder();
        OrderSagaState state = new OrderSagaState(order.getId(), OrderSagaStep.INVENTORY_RESERVATION_PENDING, "{}");

        when(processedEventRepository.existsById(any())).thenReturn(false);
        when(orderWriteRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));
        when(sagaStateRepository.findById(order.getId())).thenReturn(Optional.of(state));

        orchestrator.handleInventoryReserved(UUID.randomUUID(), order.getId(), "corr-1");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.INVENTORY_RESERVED);
        assertThat(state.getCurrentStep()).isEqualTo(OrderSagaStep.PAYMENT_AUTHORIZATION_PENDING);

        orchestrator.handlePaymentSucceeded(UUID.randomUUID(), order.getId(), UUID.randomUUID(), "corr-1");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(state.getCurrentStep()).isEqualTo(OrderSagaStep.FULFILLMENT_PENDING);

        orchestrator.handleShippingDispatched(UUID.randomUUID(), order.getId(), "TRK-777", "corr-1");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(state.getCurrentStep()).isEqualTo(OrderSagaStep.SHIPPED);

        orchestrator.handleShippingDelivered(UUID.randomUUID(), order.getId(), "TRK-777", "corr-1");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(state.getCurrentStep()).isEqualTo(OrderSagaStep.COMPLETED);

        ArgumentCaptor<OrderOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OrderOutboxEvent.class);
        verify(outboxRepository, times(4)).save(outboxCaptor.capture());
        List<String> emittedTopics = outboxCaptor.getAllValues().stream()
                .map(OrderOutboxEvent::getEventType)
                .toList();
        assertThat(emittedTopics).containsExactly(
                OrderSagaOrchestrator.TOPIC_PAYMENT_AUTHORIZE_CMD,
                OrderSagaOrchestrator.TOPIC_INVENTORY_COMMIT_CMD,
                OrderSagaOrchestrator.TOPIC_SHIPPING_CREATE_CMD,
                OrderSagaOrchestrator.TOPIC_ORDER_CONFIRMED
        );
        verify(projectionUpdater).onTrackingAssigned(order.getId(), OrderStatus.DELIVERED, "TRK-777");
    }

    @Test
    void inventoryReservationFailureCancelsOrderOutOfStockWithoutReleasingStock() {
        Order order = createPendingOrder();
        OrderSagaState state = new OrderSagaState(order.getId(), OrderSagaStep.INVENTORY_RESERVATION_PENDING, "{}");

        when(processedEventRepository.existsById(any())).thenReturn(false);
        when(orderWriteRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));
        when(sagaStateRepository.findById(order.getId())).thenReturn(Optional.of(state));

        orchestrator.handleInventoryReservationFailed(UUID.randomUUID(), order.getId(), "Out of stock for SKU-1", "corr-2");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED_OUT_OF_STOCK);
        assertThat(order.getFailureReason()).isEqualTo("Out of stock for SKU-1");
        assertThat(state.getCurrentStep()).isEqualTo(OrderSagaStep.FAILED_OUT_OF_STOCK);

        ArgumentCaptor<OrderOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OrderOutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo(OrderSagaOrchestrator.TOPIC_ORDER_CANCELLED);
    }

    @Test
    void paymentFailureCancelsOrderAndEmitsCompensatingInventoryReleaseCommand() {
        Order order = createPendingOrder();
        order.markInventoryReserved();
        OrderSagaState state = new OrderSagaState(order.getId(), OrderSagaStep.PAYMENT_AUTHORIZATION_PENDING, "{}");

        when(processedEventRepository.existsById(any())).thenReturn(false);
        when(orderWriteRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));
        when(sagaStateRepository.findById(order.getId())).thenReturn(Optional.of(state));

        orchestrator.handlePaymentFailed(UUID.randomUUID(), order.getId(), "Card declined", "corr-3");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED_PAYMENT_FAILED);
        assertThat(state.getCurrentStep()).isEqualTo(OrderSagaStep.FAILED_PAYMENT);

        ArgumentCaptor<OrderOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OrderOutboxEvent.class);
        verify(outboxRepository, times(2)).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getAllValues())
                .extracting(OrderOutboxEvent::getEventType)
                .containsExactly(OrderSagaOrchestrator.TOPIC_INVENTORY_RELEASE_CMD, OrderSagaOrchestrator.TOPIC_ORDER_CANCELLED);
    }

    @Test
    void duplicateEventIdIsIgnoredIdempotently() {
        UUID eventId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(true);

        orchestrator.handleInventoryReserved(eventId, UUID.randomUUID(), "corr-dup");

        verify(processedEventRepository, never()).save(any(ProcessedEvent.class));
        verify(orderWriteRepository, never()).findWithItemsById(any());
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void latePaymentSucceededForCancelledOrderEmitsRefundAndInventoryRelease() {
        Order order = createPendingOrder();
        order.cancelByUser("User cancelled early");

        when(processedEventRepository.existsById(any())).thenReturn(false);
        when(orderWriteRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));

        orchestrator.handlePaymentSucceeded(UUID.randomUUID(), order.getId(), UUID.randomUUID(), "corr-late");

        ArgumentCaptor<OrderOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OrderOutboxEvent.class);
        verify(outboxRepository, times(2)).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getAllValues())
                .extracting(OrderOutboxEvent::getEventType)
                .containsExactly(OrderSagaOrchestrator.TOPIC_PAYMENT_REFUND_CMD, OrderSagaOrchestrator.TOPIC_INVENTORY_RELEASE_CMD);
    }

    private Order createPendingOrder() {
        Order order = Order.create(
                UUID.randomUUID(), "ORD-20261128-SAGA01", UUID.randomUUID(),
                10000L, 0L, 0L, 0L, "USD", "{\"city\":\"Austin\"}", "idem-saga-" + UUID.randomUUID()
        );
        order.addItem(OrderItem.create("SKU-1", "Test Product", 5000L, 2));
        return order;
    }
}
