package com.ecommerce.common.event;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BaseEventTest {

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void createsEnvelopeWithMdcCorrelationId() {
        MDC.put(CorrelationIdConstants.MDC_KEY, "corr-abc");

        BaseEvent<Map<String, String>> event = BaseEvent.of(
                "OrderCreatedEvent",
                "order-service",
                Map.of("orderId", "ord-1")
        );

        assertThat(event.eventId()).isNotNull();
        assertThat(event.eventType()).isEqualTo("OrderCreatedEvent");
        assertThat(event.eventVersion()).isEqualTo(1);
        assertThat(event.occurredAt()).isNotNull();
        assertThat(event.correlationId()).isEqualTo("corr-abc");
        assertThat(event.producer()).isEqualTo("order-service");
        assertThat(event.payload()).containsEntry("orderId", "ord-1");
    }
}
