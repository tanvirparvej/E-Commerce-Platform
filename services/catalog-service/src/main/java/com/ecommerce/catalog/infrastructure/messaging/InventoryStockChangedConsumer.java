package com.ecommerce.catalog.infrastructure.messaging;

import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.model.ProcessedEvent;
import com.ecommerce.catalog.domain.repository.ProcessedEventRepository;
import com.ecommerce.catalog.infrastructure.messaging.event.InventoryStockChangedPayload;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumes inventory.stock.changed events to keep product_read_view in_stock status fresh and evict Redis cache.
 */
@Component
public class InventoryStockChangedConsumer {

    private static final Logger log = LoggerFactory.getLogger(InventoryStockChangedConsumer.class);

    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEventRepository;
    private final ProductProjectionUpdater projectionUpdater;

    public InventoryStockChangedConsumer(
            ObjectMapper objectMapper,
            ProcessedEventRepository processedEventRepository,
            ProductProjectionUpdater projectionUpdater
    ) {
        this.objectMapper = objectMapper;
        this.processedEventRepository = processedEventRepository;
        this.projectionUpdater = projectionUpdater;
    }

    @KafkaListener(
            topics = CatalogTopicConstants.INVENTORY_STOCK_CHANGED,
            groupId = "${spring.kafka.consumer.group-id:catalog-service}"
    )
    @Transactional
    public void handleStockChanged(String rawMessage) throws Exception {
        BaseEvent<InventoryStockChangedPayload> event = objectMapper.readValue(
                rawMessage,
                new TypeReference<BaseEvent<InventoryStockChangedPayload>>() {
                }
        );

        if (event.eventId() != null && processedEventRepository.existsById(event.eventId())) {
            log.debug("Skipping duplicate inventory.stock.changed eventId={}", event.eventId());
            return;
        }

        String previousMdc = MDC.get(CorrelationIdConstants.MDC_KEY);
        if (event.correlationId() != null && !event.correlationId().isBlank()) {
            MDC.put(CorrelationIdConstants.MDC_KEY, event.correlationId());
        }
        try {
            InventoryStockChangedPayload payload = event.payload();
            if (payload != null && payload.sku() != null && !payload.sku().isBlank()) {
                boolean inStock = payload.resolveInStock();
                projectionUpdater.updateStockStatus(payload.sku(), inStock);
                log.info("Updated catalog stock projection for sku={} inStock={}", payload.sku(), inStock);
            }
            if (event.eventId() != null) {
                String eventType = event.eventType() != null
                        ? event.eventType()
                        : CatalogTopicConstants.INVENTORY_STOCK_CHANGED;
                processedEventRepository.save(new ProcessedEvent(event.eventId(), eventType));
            }
        } finally {
            if (previousMdc != null) {
                MDC.put(CorrelationIdConstants.MDC_KEY, previousMdc);
            } else {
                MDC.remove(CorrelationIdConstants.MDC_KEY);
            }
        }
    }
}
