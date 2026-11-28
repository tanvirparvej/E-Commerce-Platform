package com.ecommerce.catalog.domain.model;

import com.ecommerce.common.outbox.BaseOutboxEvent;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Transactional outbox entity persisted in the same ACID transaction as catalog writes.
 */
@Entity
@Table(name = "outbox_events")
public class OutboxEvent extends BaseOutboxEvent {

    protected OutboxEvent() {
    }

    public OutboxEvent(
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
