package com.ecommerce.inventory.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.inventory.application.command.CommitStockCommand;
import com.ecommerce.inventory.application.command.CommitStockCommandHandler;
import com.ecommerce.inventory.application.command.InitializeStockCommand;
import com.ecommerce.inventory.application.command.InitializeStockCommandHandler;
import com.ecommerce.inventory.application.command.ReleaseStockCommand;
import com.ecommerce.inventory.application.command.ReleaseStockCommandHandler;
import com.ecommerce.inventory.application.command.ReserveStockCommand;
import com.ecommerce.inventory.application.command.ReserveStockCommandHandler;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryCommitCmdPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryReleaseCmdPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryReserveCmdPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.ProductCreatedPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.ProductCreatedPayload.SkuEventSummary;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Kafka consumer handling catalog initialization and Saga stock reservation commands.
 */
@Component
@ConditionalOnProperty(name = "inventory.kafka.listener-enabled", havingValue = "true", matchIfMissing = true)
public class InventoryKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(InventoryKafkaConsumer.class);

    private final ObjectMapper objectMapper;
    private final InitializeStockCommandHandler initializeStockHandler;
    private final ReserveStockCommandHandler reserveStockHandler;
    private final CommitStockCommandHandler commitStockHandler;
    private final ReleaseStockCommandHandler releaseStockHandler;

    public InventoryKafkaConsumer(
            ObjectMapper objectMapper,
            InitializeStockCommandHandler initializeStockHandler,
            ReserveStockCommandHandler reserveStockHandler,
            CommitStockCommandHandler commitStockHandler,
            ReleaseStockCommandHandler releaseStockHandler
    ) {
        this.objectMapper = objectMapper;
        this.initializeStockHandler = initializeStockHandler;
        this.reserveStockHandler = reserveStockHandler;
        this.commitStockHandler = commitStockHandler;
        this.releaseStockHandler = releaseStockHandler;
    }

    @KafkaListener(
            topics = InventoryTopicConstants.CATALOG_PRODUCT_CREATED,
            groupId = "${spring.kafka.consumer.group-id:inventory-service}"
    )
    public void onCatalogProductCreated(String rawMessage) {
        ParsedEnvelope<ProductCreatedPayload> parsed = parseEnvelope(rawMessage, ProductCreatedPayload.class);
        withCorrelationMdc(parsed.correlationId(), () -> {
            List<String> skus = parsed.payload().skus() == null
                    ? List.of()
                    : parsed.payload().skus().stream().map(SkuEventSummary::sku).toList();
            initializeStockHandler.handle(new InitializeStockCommand(
                    parsed.eventId(),
                    skus,
                    "DEFAULT",
                    parsed.correlationId()
            ));
        });
    }

    @KafkaListener(
            topics = InventoryTopicConstants.INVENTORY_RESERVE_CMD,
            groupId = "${spring.kafka.consumer.group-id:inventory-service}"
    )
    public void onReserveCommand(String rawMessage) {
        ParsedEnvelope<InventoryReserveCmdPayload> parsed = parseEnvelope(rawMessage, InventoryReserveCmdPayload.class);
        withCorrelationMdc(parsed.correlationId(), () ->
                reserveStockHandler.handle(new ReserveStockCommand(
                        parsed.eventId(),
                        parsed.payload().orderId(),
                        parsed.payload().items(),
                        parsed.correlationId()
                ))
        );
    }

    @KafkaListener(
            topics = InventoryTopicConstants.INVENTORY_COMMIT_CMD,
            groupId = "${spring.kafka.consumer.group-id:inventory-service}"
    )
    public void onCommitCommand(String rawMessage) {
        ParsedEnvelope<InventoryCommitCmdPayload> parsed = parseEnvelope(rawMessage, InventoryCommitCmdPayload.class);
        withCorrelationMdc(parsed.correlationId(), () ->
                commitStockHandler.handle(new CommitStockCommand(
                        parsed.eventId(),
                        parsed.payload().orderId(),
                        parsed.payload().items(),
                        parsed.correlationId()
                ))
        );
    }

    @KafkaListener(
            topics = InventoryTopicConstants.INVENTORY_RELEASE_CMD,
            groupId = "${spring.kafka.consumer.group-id:inventory-service}"
    )
    public void onReleaseCommand(String rawMessage) {
        ParsedEnvelope<InventoryReleaseCmdPayload> parsed = parseEnvelope(rawMessage, InventoryReleaseCmdPayload.class);
        withCorrelationMdc(parsed.correlationId(), () ->
                releaseStockHandler.handle(new ReleaseStockCommand(
                        parsed.eventId(),
                        parsed.payload().orderId(),
                        parsed.payload().reason(),
                        parsed.payload().items(),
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
            throw new IllegalArgumentException("Invalid inventory Kafka message payload", ex);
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
