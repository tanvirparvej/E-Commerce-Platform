package com.ecommerce.inventory.domain.model;

import com.ecommerce.common.outbox.BaseOutboxEvent;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Transactional outbox record for reliable Kafka event publishing from inventory-service.
 */
@Entity
@Table(name = "outbox_events")
public class InventoryOutboxEvent extends BaseOutboxEvent {

    protected InventoryOutboxEvent() {
    }

    public InventoryOutboxEvent(
            UUID id,
            String aggregateType,
            String aggregateId,
            String eventType,
            String payload,
            String correlationId
    ) {
        super(id, aggregateType, aggregateId, eventType, payload, correlationId);
    }
}
