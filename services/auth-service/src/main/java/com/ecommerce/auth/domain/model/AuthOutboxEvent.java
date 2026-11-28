package com.ecommerce.auth.domain.model;

import com.ecommerce.common.outbox.BaseOutboxEvent;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Transactional outbox entity persisted alongside auth domain mutations.
 */
@Entity
@Table(name = "outbox_events")
public class AuthOutboxEvent extends BaseOutboxEvent {

    protected AuthOutboxEvent() {
        super();
    }

    public AuthOutboxEvent(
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
