package com.ecommerce.order.infrastructure.messaging;

import com.ecommerce.order.application.saga.OrderSagaOrchestrator;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.InventoryReservationFailedEventPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.InventoryReservedEventPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.PaymentFailedEventPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.PaymentSucceededEventPayload;
import com.ecommerce.order.infrastructure.messaging.SagaEventPayloads.ShippingStatusEventPayload;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Kafka consumer routing Saga reply events from inventory, payment, and shipping services
 * into {@link OrderSagaOrchestrator}.
 */
@Component
@ConditionalOnProperty(name = "order.kafka.listener-enabled", havingValue = "true", matchIfMissing = true)
public class OrderSagaKafkaListener {

    private static final Logger log = LoggerFactory.getLogger(OrderSagaKafkaListener.class);

    private final OrderSagaOrchestrator sagaOrchestrator;
    private final ObjectMapper objectMapper;

    public OrderSagaKafkaListener(OrderSagaOrchestrator sagaOrchestrator, ObjectMapper objectMapper) {
        this.sagaOrchestrator = sagaOrchestrator;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "inventory.reserved", groupId = "order-service")
    public void onInventoryReserved(String message) {
        ParsedEnvelope<InventoryReservedEventPayload> parsed = parseEnvelope(message, InventoryReservedEventPayload.class);
        sagaOrchestrator.handleInventoryReserved(parsed.eventId(), parsed.payload().orderId(), parsed.correlationId());
    }

    @KafkaListener(topics = "inventory.reservation_failed", groupId = "order-service")
    public void onInventoryReservationFailed(String message) {
        ParsedEnvelope<InventoryReservationFailedEventPayload> parsed =
                parseEnvelope(message, InventoryReservationFailedEventPayload.class);
        sagaOrchestrator.handleInventoryReservationFailed(
                parsed.eventId(),
                parsed.payload().orderId(),
                parsed.payload().reason(),
                parsed.correlationId()
        );
    }

    @KafkaListener(topics = "payment.succeeded", groupId = "order-service")
    public void onPaymentSucceeded(String message) {
        ParsedEnvelope<PaymentSucceededEventPayload> parsed = parseEnvelope(message, PaymentSucceededEventPayload.class);
        sagaOrchestrator.handlePaymentSucceeded(
                parsed.eventId(),
                parsed.payload().orderId(),
                parsed.payload().paymentId(),
                parsed.correlationId()
        );
    }

    @KafkaListener(topics = "payment.failed", groupId = "order-service")
    public void onPaymentFailed(String message) {
        ParsedEnvelope<PaymentFailedEventPayload> parsed = parseEnvelope(message, PaymentFailedEventPayload.class);
        sagaOrchestrator.handlePaymentFailed(
                parsed.eventId(),
                parsed.payload().orderId(),
                parsed.payload().reason(),
                parsed.correlationId()
        );
    }

    @KafkaListener(topics = "shipping.dispatched", groupId = "order-service")
    public void onShippingDispatched(String message) {
        ParsedEnvelope<ShippingStatusEventPayload> parsed = parseEnvelope(message, ShippingStatusEventPayload.class);
        sagaOrchestrator.handleShippingDispatched(
                parsed.eventId(),
                parsed.payload().orderId(),
                parsed.payload().trackingNumber(),
                parsed.correlationId()
        );
    }

    @KafkaListener(topics = "shipping.delivered", groupId = "order-service")
    public void onShippingDelivered(String message) {
        ParsedEnvelope<ShippingStatusEventPayload> parsed = parseEnvelope(message, ShippingStatusEventPayload.class);
        sagaOrchestrator.handleShippingDelivered(
                parsed.eventId(),
                parsed.payload().orderId(),
                parsed.payload().trackingNumber(),
                parsed.correlationId()
        );
    }

    private <T> ParsedEnvelope<T> parseEnvelope(String rawJson, Class<T> payloadType) {
        try {
            JsonNode root = objectMapper.readTree(rawJson);
            UUID eventId = root.hasNonNull("eventId")
                    ? UUID.fromString(root.get("eventId").asText())
                    : UUID.randomUUID();
            String correlationId = root.hasNonNull("correlationId")
                    ? root.get("correlationId").asText()
                    : null;
            JsonNode payloadNode = root.has("payload") ? root.get("payload") : root;
            T payload = objectMapper.treeToValue(payloadNode, payloadType);
            return new ParsedEnvelope<>(eventId, correlationId, payload);
        } catch (Exception ex) {
            log.error("Failed to parse Saga Kafka message into {}", payloadType.getSimpleName(), ex);
            throw new IllegalArgumentException("Invalid Saga Kafka event payload", ex);
        }
    }

    private record ParsedEnvelope<T>(UUID eventId, String correlationId, T payload) {
    }
}
