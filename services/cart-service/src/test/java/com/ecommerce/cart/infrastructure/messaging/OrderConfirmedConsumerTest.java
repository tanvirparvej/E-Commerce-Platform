package com.ecommerce.cart.infrastructure.messaging;

import com.ecommerce.cart.domain.model.CartOwner;
import com.ecommerce.cart.domain.repository.CartRepository;
import com.ecommerce.cart.domain.repository.ProcessedEventRepository;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderConfirmedConsumerTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    private ObjectMapper objectMapper;
    private OrderConfirmedConsumer consumer;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        consumer = new OrderConfirmedConsumer(objectMapper, cartRepository, processedEventRepository);
    }

    @Test
    void clearsUserCartIdempotentlyOnOrderConfirmed() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        BaseEvent<OrderConfirmedPayload> event = new BaseEvent<>(
                eventId,
                "OrderConfirmedEvent",
                1,
                java.time.Instant.now(),
                "corr-123",
                "order-service",
                new OrderConfirmedPayload(orderId, userId)
        );
        String rawJson = objectMapper.writeValueAsString(event);

        when(processedEventRepository.claimEvent(eventId)).thenReturn(true, false);

        consumer.onOrderConfirmed(rawJson);
        consumer.onOrderConfirmed(rawJson);

        verify(cartRepository).deleteByOwner(CartOwner.user(userId));
        verify(processedEventRepository, never()).releaseEvent(eventId);
        assertThat(MDC.get(CorrelationIdConstants.MDC_KEY)).isNull();
    }

    @Test
    void releasesClaimedEventWhenCartDeletionFails() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        BaseEvent<OrderConfirmedPayload> event = BaseEvent.of(
                "OrderConfirmedEvent",
                "order-service",
                "corr-456",
                new OrderConfirmedPayload(UUID.randomUUID(), userId)
        );
        BaseEvent<OrderConfirmedPayload> fixedEvent = new BaseEvent<>(
                eventId,
                event.eventType(),
                event.eventVersion(),
                event.occurredAt(),
                event.correlationId(),
                event.producer(),
                event.payload()
        );

        when(processedEventRepository.claimEvent(eventId)).thenReturn(true);
        doThrow(new RuntimeException("Redis unavailable"))
                .when(cartRepository).deleteByOwner(CartOwner.user(userId));

        assertThatThrownBy(() -> consumer.handleOrderConfirmed(fixedEvent))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Redis unavailable");

        verify(processedEventRepository).releaseEvent(eventId);
        assertThat(MDC.get(CorrelationIdConstants.MDC_KEY)).isNull();
    }

    @Test
    void rejectsMalformedOrIncompleteMessages() {
        assertThatThrownBy(() -> consumer.onOrderConfirmed("{bad-json"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> consumer.handleOrderConfirmed(null))
                .isInstanceOf(IllegalArgumentException.class);

        BaseEvent<OrderConfirmedPayload> missingUser = BaseEvent.of(
                "OrderConfirmedEvent",
                "order-service",
                new OrderConfirmedPayload(UUID.randomUUID(), null)
        );
        assertThatThrownBy(() -> consumer.handleOrderConfirmed(missingUser))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
