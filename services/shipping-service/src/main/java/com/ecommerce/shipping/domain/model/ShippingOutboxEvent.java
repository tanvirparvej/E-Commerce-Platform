package com.ecommerce.shipping.domain.model;

import com.ecommerce.common.outbox.BaseOutboxEvent;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Transactional outbox record for reliable Kafka event publishing from shipping-service.
 */
@Entity
@Table(name = "outbox_events")
public class ShippingOutboxEvent extends BaseOutboxEvent {

    protected ShippingOutboxEvent() {
    }

    public ShippingOutboxEvent(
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
