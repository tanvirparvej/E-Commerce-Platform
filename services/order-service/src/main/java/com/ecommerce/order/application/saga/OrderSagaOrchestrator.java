package com.ecommerce.order.application.saga;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.order.application.projection.OrderSummaryProjectionUpdater;
import com.ecommerce.order.domain.model.Order;
import com.ecommerce.order.domain.model.OrderOutboxEvent;
import com.ecommerce.order.domain.model.OrderSagaState;
import com.ecommerce.order.domain.model.OrderStatus;
import com.ecommerce.order.domain.model.ProcessedEvent;
import com.ecommerce.order.domain.repository.OrderOutboxRepository;
import com.ecommerce.order.domain.repository.OrderSagaStateRepository;
import com.ecommerce.order.domain.repository.OrderWriteRepository;
import com.ecommerce.order.domain.repository.ProcessedEventRepository;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.InventoryCommitCmdPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.InventoryItemQuantity;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.InventoryReleaseCmdPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.InventoryReserveCmdPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.OrderCancelledEventPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.OrderConfirmedEventPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.OrderCreatedEventPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.OrderItemSnapshot;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.PaymentAuthorizeCmdPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.PaymentRefundCmdPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.ShippingCreateCmdPayload;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Orchestrated Saga state machine driving inventory reservation, payment authorization,
 * fulfillment commands, and compensating actions via the transactional outbox.
 */
@Service
public class OrderSagaOrchestrator {

    public static final String TOPIC_ORDER_CREATED = "order.created";
    public static final String TOPIC_ORDER_CONFIRMED = "order.confirmed";
    public static final String TOPIC_ORDER_CANCELLED = "order.cancelled";
    public static final String TOPIC_INVENTORY_RESERVE_CMD = "inventory.reserve.cmd";
    public static final String TOPIC_INVENTORY_COMMIT_CMD = "inventory.commit.cmd";
    public static final String TOPIC_INVENTORY_RELEASE_CMD = "inventory.release.cmd";
    public static final String TOPIC_PAYMENT_AUTHORIZE_CMD = "payment.authorize.cmd";
    public static final String TOPIC_PAYMENT_REFUND_CMD = "payment.refund.cmd";
    public static final String TOPIC_SHIPPING_CREATE_CMD = "shipping.create.cmd";

    private static final String PRODUCER = "order-service";

    private final OrderWriteRepository orderWriteRepository;
    private final OrderSagaStateRepository sagaStateRepository;
    private final OrderOutboxRepository outboxRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OrderSummaryProjectionUpdater projectionUpdater;
    private final ObjectMapper objectMapper;

    public OrderSagaOrchestrator(
            OrderWriteRepository orderWriteRepository,
            OrderSagaStateRepository sagaStateRepository,
            OrderOutboxRepository outboxRepository,
            ProcessedEventRepository processedEventRepository,
            OrderSummaryProjectionUpdater projectionUpdater,
            ObjectMapper objectMapper
    ) {
        this.orderWriteRepository = orderWriteRepository;
        this.sagaStateRepository = sagaStateRepository;
        this.outboxRepository = outboxRepository;
        this.processedEventRepository = processedEventRepository;
        this.projectionUpdater = projectionUpdater;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void startOrderSaga(Order order, String correlationId) {
        String resolvedCorrelation = CorrelationIdConstants.getOrGenerate(correlationId);
        List<OrderItemSnapshot> itemSnapshots = order.getItems().stream()
                .map(i -> new OrderItemSnapshot(
                        i.getSku(),
                        i.getProductName(),
                        i.getUnitPriceCents(),
                        i.getQuantity(),
                        i.getLineTotalCents()
                ))
                .toList();

        OrderSagaState sagaState = new OrderSagaState(
                order.getId(),
                OrderSagaStep.INVENTORY_RESERVATION_PENDING,
                serializeJson(Map.of(
                        "orderId", order.getId().toString(),
                        "orderNumber", order.getOrderNumber(),
                        "totalCents", order.getTotalCents()
                ))
        );
        sagaStateRepository.save(sagaState);

        enqueueOutbox(
                order.getId(),
                TOPIC_ORDER_CREATED,
                resolvedCorrelation,
                new OrderCreatedEventPayload(
                        order.getId(),
                        order.getOrderNumber(),
                        order.getUserId(),
                        order.getTotalCents(),
                        order.getCurrency(),
                        itemSnapshots
                )
        );

        enqueueOutbox(
                order.getId(),
                TOPIC_INVENTORY_RESERVE_CMD,
                resolvedCorrelation,
                new InventoryReserveCmdPayload(
                        order.getId(),
                        order.getUserId(),
                        toItemQuantities(order)
                )
        );
    }

    @Transactional
    public void handleInventoryReserved(UUID eventId, UUID orderId, String correlationId) {
        if (!claimEvent(eventId, "inventory.reserved")) {
            return;
        }
        String resolvedCorrelation = CorrelationIdConstants.getOrGenerate(correlationId);
        Order order = loadOrder(orderId);

        if (order.getStatus().isCancelled()) {
            enqueueOutbox(
                    order.getId(),
                    TOPIC_INVENTORY_RELEASE_CMD,
                    resolvedCorrelation,
                    new InventoryReleaseCmdPayload(order.getId(), "Order cancelled prior to reservation confirmation", toItemQuantities(order))
            );
            return;
        }

        if (order.getStatus() != OrderStatus.PENDING) {
            return;
        }

        order.markInventoryReserved();
        orderWriteRepository.save(order);
        projectionUpdater.onStatusUpdated(order);

        updateSagaStep(orderId, OrderSagaStep.PAYMENT_AUTHORIZATION_PENDING, Map.of("inventoryReserved", true));

        enqueueOutbox(
                order.getId(),
                TOPIC_PAYMENT_AUTHORIZE_CMD,
                resolvedCorrelation,
                new PaymentAuthorizeCmdPayload(
                        order.getId(),
                        order.getUserId(),
                        order.getTotalCents(),
                        order.getCurrency()
                )
        );
    }

    @Transactional
    public void handleInventoryReservationFailed(UUID eventId, UUID orderId, String reason, String correlationId) {
        if (!claimEvent(eventId, "inventory.reservation_failed")) {
            return;
        }
        String resolvedCorrelation = CorrelationIdConstants.getOrGenerate(correlationId);
        Order order = loadOrder(orderId);
        if (order.getStatus().isCancelled()) {
            return;
        }

        order.cancelOutOfStock(reason);
        orderWriteRepository.save(order);
        projectionUpdater.onStatusUpdated(order);

        updateSagaStep(orderId, OrderSagaStep.FAILED_OUT_OF_STOCK, Map.of("failureReason", order.getFailureReason()));

        enqueueOutbox(
                order.getId(),
                TOPIC_ORDER_CANCELLED,
                resolvedCorrelation,
                new OrderCancelledEventPayload(order.getId(), order.getOrderNumber(), order.getUserId(), order.getFailureReason())
        );
    }

    @Transactional
    public void handlePaymentSucceeded(UUID eventId, UUID orderId, UUID paymentId, String correlationId) {
        if (!claimEvent(eventId, "payment.succeeded")) {
            return;
        }
        String resolvedCorrelation = CorrelationIdConstants.getOrGenerate(correlationId);
        Order order = loadOrder(orderId);

        if (order.getStatus().isCancelled()) {
            enqueueOutbox(
                    order.getId(),
                    TOPIC_PAYMENT_REFUND_CMD,
                    resolvedCorrelation,
                    new PaymentRefundCmdPayload(order.getId(), order.getUserId(), order.getTotalCents(), order.getCurrency(), "Order cancelled before payment completion")
            );
            enqueueOutbox(
                    order.getId(),
                    TOPIC_INVENTORY_RELEASE_CMD,
                    resolvedCorrelation,
                    new InventoryReleaseCmdPayload(order.getId(), "Order cancelled before payment completion", toItemQuantities(order))
            );
            return;
        }

        if (order.getStatus() == OrderStatus.CONFIRMED) {
            return;
        }

        order.markConfirmed();
        orderWriteRepository.save(order);
        projectionUpdater.onStatusUpdated(order);

        updateSagaStep(orderId, OrderSagaStep.FULFILLMENT_PENDING, Map.of(
                "paymentId", paymentId != null ? paymentId.toString() : ""
        ));

        enqueueOutbox(
                order.getId(),
                TOPIC_INVENTORY_COMMIT_CMD,
                resolvedCorrelation,
                new InventoryCommitCmdPayload(order.getId(), toItemQuantities(order))
        );
        enqueueOutbox(
                order.getId(),
                TOPIC_SHIPPING_CREATE_CMD,
                resolvedCorrelation,
                new ShippingCreateCmdPayload(order.getId(), order.getUserId(), order.getShippingAddressJson())
        );
        enqueueOutbox(
                order.getId(),
                TOPIC_ORDER_CONFIRMED,
                resolvedCorrelation,
                new OrderConfirmedEventPayload(order.getId(), order.getOrderNumber(), order.getUserId(), order.getTotalCents(), order.getCurrency())
        );
    }

    @Transactional
    public void handlePaymentFailed(UUID eventId, UUID orderId, String reason, String correlationId) {
        if (!claimEvent(eventId, "payment.failed")) {
            return;
        }
        String resolvedCorrelation = CorrelationIdConstants.getOrGenerate(correlationId);
        Order order = loadOrder(orderId);
        if (order.getStatus().isCancelled()) {
            return;
        }

        order.cancelPaymentFailed(reason);
        orderWriteRepository.save(order);
        projectionUpdater.onStatusUpdated(order);

        updateSagaStep(orderId, OrderSagaStep.FAILED_PAYMENT, Map.of("failureReason", order.getFailureReason()));

        enqueueOutbox(
                order.getId(),
                TOPIC_INVENTORY_RELEASE_CMD,
                resolvedCorrelation,
                new InventoryReleaseCmdPayload(order.getId(), order.getFailureReason(), toItemQuantities(order))
        );
        enqueueOutbox(
                order.getId(),
                TOPIC_ORDER_CANCELLED,
                resolvedCorrelation,
                new OrderCancelledEventPayload(order.getId(), order.getOrderNumber(), order.getUserId(), order.getFailureReason())
        );
    }

    @Transactional
    public void handleShippingDispatched(UUID eventId, UUID orderId, String trackingNumber, String correlationId) {
        if (!claimEvent(eventId, "shipping.dispatched")) {
            return;
        }
        Order order = loadOrder(orderId);
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            return;
        }

        order.markShipped();
        orderWriteRepository.save(order);
        projectionUpdater.onTrackingAssigned(order.getId(), order.getStatus(), trackingNumber);

        updateSagaStep(orderId, OrderSagaStep.SHIPPED, Map.of(
                "trackingNumber", trackingNumber != null ? trackingNumber : ""
        ));
    }

    @Transactional
    public void handleShippingDelivered(UUID eventId, UUID orderId, String trackingNumber, String correlationId) {
        if (!claimEvent(eventId, "shipping.delivered")) {
            return;
        }
        Order order = loadOrder(orderId);
        if (order.getStatus() != OrderStatus.SHIPPED && order.getStatus() != OrderStatus.CONFIRMED) {
            return;
        }

        order.markDelivered();
        orderWriteRepository.save(order);
        projectionUpdater.onTrackingAssigned(order.getId(), order.getStatus(), trackingNumber);

        updateSagaStep(orderId, OrderSagaStep.COMPLETED, Map.of(
                "trackingNumber", trackingNumber != null ? trackingNumber : ""
        ));
    }

    @Transactional
    public void compensateOnUserCancellation(
            Order order,
            OrderStatus previousStatus,
            String reason,
            String correlationId
    ) {
        String resolvedCorrelation = CorrelationIdConstants.getOrGenerate(correlationId);
        String cancelReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Cancelled by customer";

        updateSagaStep(order.getId(), OrderSagaStep.CANCELLED, Map.of(
                "previousStatus", previousStatus.name(),
                "reason", cancelReason
        ));

        if (previousStatus == OrderStatus.PENDING
                || previousStatus == OrderStatus.INVENTORY_RESERVED
                || previousStatus == OrderStatus.CONFIRMED) {
            enqueueOutbox(
                    order.getId(),
                    TOPIC_INVENTORY_RELEASE_CMD,
                    resolvedCorrelation,
                    new InventoryReleaseCmdPayload(order.getId(), cancelReason, toItemQuantities(order))
            );
        }

        if (previousStatus == OrderStatus.CONFIRMED) {
            enqueueOutbox(
                    order.getId(),
                    TOPIC_PAYMENT_REFUND_CMD,
                    resolvedCorrelation,
                    new PaymentRefundCmdPayload(order.getId(), order.getUserId(), order.getTotalCents(), order.getCurrency(), cancelReason)
            );
        }

        enqueueOutbox(
                order.getId(),
                TOPIC_ORDER_CANCELLED,
                resolvedCorrelation,
                new OrderCancelledEventPayload(order.getId(), order.getOrderNumber(), order.getUserId(), cancelReason)
        );
    }

    private boolean claimEvent(UUID eventId, String eventType) {
        if (eventId == null || processedEventRepository.existsById(eventId)) {
            return false;
        }
        processedEventRepository.save(new ProcessedEvent(eventId, eventType));
        return true;
    }

    private Order loadOrder(UUID orderId) {
        return orderWriteRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found: " + orderId));
    }

    private void updateSagaStep(UUID orderId, OrderSagaStep nextStep, Map<String, Object> payloadMap) {
        String json = serializeJson(payloadMap);
        OrderSagaState state = sagaStateRepository.findById(orderId)
                .orElseGet(() -> new OrderSagaState(orderId, nextStep, json));
        state.transitionTo(nextStep, json);
        sagaStateRepository.save(state);
    }

    private <T> void enqueueOutbox(UUID orderId, String eventType, String correlationId, T payload) {
        BaseEvent<T> envelope = BaseEvent.of(eventType, PRODUCER, correlationId, payload);
        OrderOutboxEvent outboxEvent = OrderOutboxEvent.create(
                orderId.toString(),
                eventType,
                serializeJson(envelope),
                envelope.correlationId()
        );
        outboxRepository.save(outboxEvent);
    }

    private List<InventoryItemQuantity> toItemQuantities(Order order) {
        return order.getItems().stream()
                .map(i -> new InventoryItemQuantity(i.getSku(), i.getQuantity()))
                .toList();
    }

    private String serializeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize Saga JSON payload", ex);
        }
    }
}
