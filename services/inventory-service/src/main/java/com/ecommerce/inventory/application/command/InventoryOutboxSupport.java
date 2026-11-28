package com.ecommerce.inventory.application.command;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.inventory.domain.exception.InvalidInventoryStateException;
import com.ecommerce.inventory.domain.model.InventoryItem;
import com.ecommerce.inventory.domain.model.InventoryOutboxEvent;
import com.ecommerce.inventory.domain.repository.InventoryOutboxRepository;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryStockChangedPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryTopicConstants;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/**
 * Helper for serializing {@link BaseEvent} envelopes into the transactional {@code outbox_events} table.
 */
@Component
public class InventoryOutboxSupport {

    private final InventoryOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public InventoryOutboxSupport(InventoryOutboxRepository outboxRepository, ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    public <T> void enqueueEvent(
            String aggregateType,
            String aggregateId,
            String eventType,
            T payload,
            String correlationId
    ) {
        String effectiveCorrelationId = CorrelationIdConstants.getOrGenerate(correlationId);
        BaseEvent<T> envelope = BaseEvent.of(
                eventType,
                InventoryTopicConstants.SERVICE_NAME,
                effectiveCorrelationId,
                payload
        );
        outboxRepository.save(new InventoryOutboxEvent(
                envelope.eventId(),
                aggregateType,
                aggregateId,
                eventType,
                writeJson(envelope),
                effectiveCorrelationId
        ));
    }

    public void enqueueStockChanged(InventoryItem item, String correlationId) {
        enqueueEvent(
                "InventoryItem",
                item.getSku(),
                InventoryTopicConstants.INVENTORY_STOCK_CHANGED,
                new InventoryStockChangedPayload(
                        item.getSku(),
                        item.getAvailableQty(),
                        item.isInStock()
                ),
                correlationId
        );
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new InvalidInventoryStateException("SERIALIZATION_ERROR", "Failed to serialize inventory outbox event");
        }
    }
}
