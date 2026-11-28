package com.ecommerce.common.event;

import com.ecommerce.common.correlation.CorrelationIdConstants;

import java.time.Instant;
import java.util.UUID;

/**
 * Standard Kafka domain event envelope emitted through transactional outbox tables.
 */
public record BaseEvent<T>(
        UUID eventId,
        String eventType,
        int eventVersion,
        Instant occurredAt,
        String correlationId,
        String producer,
        T payload
) {
    public static <T> BaseEvent<T> of(String eventType, String producer, T payload) {
        return of(eventType, 1, producer, CorrelationIdConstants.currentOrGenerate(), payload);
    }

    public static <T> BaseEvent<T> of(String eventType, String producer, String correlationId, T payload) {
        return of(eventType, 1, producer, correlationId, payload);
    }

    public static <T> BaseEvent<T> of(
            String eventType,
            int eventVersion,
            String producer,
            String correlationId,
            T payload
    ) {
        return new BaseEvent<>(
                UUID.randomUUID(),
                eventType,
                eventVersion,
                Instant.now(),
                CorrelationIdConstants.getOrGenerate(correlationId),
                producer,
                payload
        );
    }
}
