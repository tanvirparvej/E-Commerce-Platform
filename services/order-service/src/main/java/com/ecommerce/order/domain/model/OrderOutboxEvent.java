package com.ecommerce.order.domain.model;

import com.ecommerce.common.outbox.BaseOutboxEvent;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Transactional outbox row for order domain events and Saga commands.
 */
@Entity
@Table(name = "outbox_events")
public class OrderOutboxEvent extends BaseOutboxEvent {

    protected OrderOutboxEvent() {
    }

    public OrderOutboxEvent(
            UUID id,
            String aggregateType,
            String aggregateId,
            String eventType,
            String payload,
            String correlationId
    ) {
        super(id, aggregateType, aggregateId, eventType, payload, correlationId);
    }

    public static OrderOutboxEvent create(
            String aggregateId,
            String eventType,
            String payload,
            String correlationId
    ) {
        return new OrderOutboxEvent(
                UUID.randomUUID(),
                "Order",
                aggregateId,
                eventType,
                payload,
                correlationId
        );
    }
}
