package com.ecommerce.shipping.infrastructure.messaging;

import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.shipping.domain.model.Shipment;
import com.ecommerce.shipping.domain.model.ShippingOutboxEvent;
import com.ecommerce.shipping.domain.repository.ShippingOutboxRepository;
import com.ecommerce.shipping.infrastructure.messaging.ShippingEventPayloads.ShippingStatusEventPayload;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Serializes {@link BaseEvent} envelopes and persists them to {@code outbox_events} within the caller's transaction.
 */
@Component
public class ShippingOutboxRecorder {

    private final ShippingOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public ShippingOutboxRecorder(ShippingOutboxRepository outboxRepository, ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    public void enqueueStatusEvent(String topic, Shipment shipment, String correlationId) {
        ShippingStatusEventPayload payload = new ShippingStatusEventPayload(
                shipment.getOrderId(),
                shipment.getTrackingNumber()
        );
        BaseEvent<ShippingStatusEventPayload> envelope = BaseEvent.of(
                topic,
                ShippingTopicConstants.PRODUCER,
                correlationId,
                payload
        );
        ShippingOutboxEvent outboxEvent = new ShippingOutboxEvent(
                UUID.randomUUID(),
                "Shipment",
                shipment.getOrderId().toString(),
                topic,
                serialize(envelope),
                envelope.correlationId()
        );
        outboxRepository.save(outboxEvent);
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize shipping outbox event payload", ex);
        }
    }
}
