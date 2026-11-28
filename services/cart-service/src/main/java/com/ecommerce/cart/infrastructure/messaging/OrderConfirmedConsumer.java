package com.ecommerce.cart.infrastructure.messaging;

import com.ecommerce.cart.domain.model.CartOwner;
import com.ecommerce.cart.domain.repository.CartRepository;
import com.ecommerce.cart.domain.repository.ProcessedEventRepository;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes order.confirmed events and clears the confirmed customer's Redis cart idempotently.
 */
@Component
public class OrderConfirmedConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderConfirmedConsumer.class);
    private static final TypeReference<BaseEvent<OrderConfirmedPayload>> EVENT_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;
    private final CartRepository cartRepository;
    private final ProcessedEventRepository processedEventRepository;

    public OrderConfirmedConsumer(
            ObjectMapper objectMapper,
            CartRepository cartRepository,
            ProcessedEventRepository processedEventRepository
    ) {
        this.objectMapper = objectMapper;
        this.cartRepository = cartRepository;
        this.processedEventRepository = processedEventRepository;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.order-confirmed:order.confirmed}",
            groupId = "${spring.application.name:cart-service}"
    )
    public void onOrderConfirmed(String rawMessage) {
        BaseEvent<OrderConfirmedPayload> event;
        try {
            event = objectMapper.readValue(rawMessage, EVENT_TYPE);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Failed to deserialize order.confirmed event payload", ex);
        }
        handleOrderConfirmed(event);
    }

    public void handleOrderConfirmed(BaseEvent<OrderConfirmedPayload> event) {
        if (event == null || event.eventId() == null) {
            throw new IllegalArgumentException("order.confirmed event and eventId must not be null");
        }
        OrderConfirmedPayload payload = event.payload();
        if (payload == null || payload.userId() == null) {
            throw new IllegalArgumentException("order.confirmed payload and userId must not be null");
        }

        String correlationId = CorrelationIdConstants.getOrGenerate(event.correlationId());
        MDC.put(CorrelationIdConstants.MDC_KEY, correlationId);
        try {
            if (!processedEventRepository.claimEvent(event.eventId())) {
                log.debug("Skipping duplicate order.confirmed event [eventId={}, userId={}]",
                        event.eventId(), payload.userId());
                return;
            }
            try {
                cartRepository.deleteByOwner(CartOwner.user(payload.userId()));
                log.info("Cleared cart for user {} on order.confirmed [eventId={}, orderId={}]",
                        payload.userId(), event.eventId(), payload.orderId());
            } catch (RuntimeException ex) {
                processedEventRepository.releaseEvent(event.eventId());
                throw ex;
            }
        } finally {
            MDC.remove(CorrelationIdConstants.MDC_KEY);
        }
    }
}
