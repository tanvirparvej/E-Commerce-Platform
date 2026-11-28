package com.ecommerce.payment.domain.model;

import com.ecommerce.common.outbox.BaseOutboxEvent;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Transactional outbox record for reliable Kafka event publishing from payment-service.
 */
@Entity
@Table(name = "outbox_events")
public class PaymentOutboxEvent extends BaseOutboxEvent {

    protected PaymentOutboxEvent() {
    }

    public PaymentOutboxEvent(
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
