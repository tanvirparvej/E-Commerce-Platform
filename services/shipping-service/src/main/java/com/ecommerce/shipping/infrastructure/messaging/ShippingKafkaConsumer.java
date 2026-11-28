package com.ecommerce.shipping.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.shipping.application.command.CreateShipmentCommand;
import com.ecommerce.shipping.application.command.CreateShipmentCommandHandler;
import com.ecommerce.shipping.infrastructure.messaging.ShippingEventPayloads.ShippingCreateCmdPayload;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Kafka consumer handling {@code shipping.create.cmd} Saga commands from {@code order-service}.
 */
@Component
@ConditionalOnProperty(name = "shipping.kafka.listener-enabled", havingValue = "true", matchIfMissing = true)
public class ShippingKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(ShippingKafkaConsumer.class);

    private final ObjectMapper objectMapper;
    private final CreateShipmentCommandHandler createShipmentCommandHandler;

    public ShippingKafkaConsumer(
            ObjectMapper objectMapper,
            CreateShipmentCommandHandler createShipmentCommandHandler
    ) {
        this.objectMapper = objectMapper;
        this.createShipmentCommandHandler = createShipmentCommandHandler;
    }

    @KafkaListener(
            topics = ShippingTopicConstants.SHIPPING_CREATE_CMD,
            groupId = "${spring.kafka.consumer.group-id:shipping-service}"
    )
    public void onCreateShipmentCommand(String rawMessage) {
        ParsedEnvelope<ShippingCreateCmdPayload> parsed = parseEnvelope(rawMessage, ShippingCreateCmdPayload.class);
        withCorrelationMdc(parsed.correlationId(), () ->
                createShipmentCommandHandler.handle(new CreateShipmentCommand(
                        parsed.eventId(),
                        parsed.payload().orderId(),
                        parsed.payload().userId(),
                        parsed.payload().shippingAddressJson(),
                        parsed.correlationId()
                ))
        );
    }

    private <T> ParsedEnvelope<T> parseEnvelope(String rawJson, Class<T> payloadType) {
        try {
            JsonNode root = objectMapper.readTree(rawJson);
            UUID eventId = root.hasNonNull("eventId")
                    ? UUID.fromString(root.get("eventId").asText())
                    : UUID.randomUUID();
            String correlationId = root.hasNonNull("correlationId")
                    ? root.get("correlationId").asText()
                    : null;
            JsonNode payloadNode = root.has("payload") ? root.get("payload") : root;
            T payload = objectMapper.treeToValue(payloadNode, payloadType);
            return new ParsedEnvelope<>(eventId, correlationId, payload);
        } catch (Exception ex) {
            log.error("Failed to parse Kafka message into {}", payloadType.getSimpleName(), ex);
            throw new IllegalArgumentException("Invalid shipping Kafka message payload", ex);
        }
    }

    private void withCorrelationMdc(String correlationId, Runnable action) {
        String previousMdc = MDC.get(CorrelationIdConstants.MDC_KEY);
        if (correlationId != null && !correlationId.isBlank()) {
            MDC.put(CorrelationIdConstants.MDC_KEY, correlationId);
        }
        try {
            action.run();
        } finally {
            if (previousMdc != null) {
                MDC.put(CorrelationIdConstants.MDC_KEY, previousMdc);
            } else {
                MDC.remove(CorrelationIdConstants.MDC_KEY);
            }
        }
    }

    private record ParsedEnvelope<T>(UUID eventId, String correlationId, T payload) {
    }
}
