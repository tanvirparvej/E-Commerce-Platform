package com.ecommerce.catalog.infrastructure.messaging;

import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.model.OutboxEvent;
import com.ecommerce.catalog.domain.model.ProcessedEvent;
import com.ecommerce.catalog.domain.repository.OutboxEventWriteRepository;
import com.ecommerce.catalog.domain.repository.ProcessedEventRepository;
import com.ecommerce.catalog.infrastructure.messaging.event.InventoryStockChangedPayload;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.common.outbox.OutboxStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogMessagingTest {

    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private ProductProjectionUpdater projectionUpdater;
    @Mock
    private OutboxEventWriteRepository outboxRepository;
    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private ObjectMapper objectMapper;
    private InventoryStockChangedConsumer stockConsumer;
    private CatalogOutboxPublisher outboxPublisher;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        stockConsumer = new InventoryStockChangedConsumer(objectMapper, processedEventRepository, projectionUpdater);
        outboxPublisher = new CatalogOutboxPublisher(outboxRepository, kafkaTemplate, 50);
    }

    @Test
    void inventoryStockChangedUpdatesProjectionAndDeduplicatesProcessedEvents() throws Exception {
        BaseEvent<InventoryStockChangedPayload> event = BaseEvent.of(
                CatalogTopicConstants.INVENTORY_STOCK_CHANGED,
                "inventory-service",
                "corr-123",
                new InventoryStockChangedPayload("SKU-1", 0, false)
        );
        String raw = objectMapper.writeValueAsString(event);

        when(processedEventRepository.existsById(event.eventId())).thenReturn(false, true);

        stockConsumer.handleStockChanged(raw);
        verify(projectionUpdater).updateStockStatus("SKU-1", false);
        verify(processedEventRepository).save(any(ProcessedEvent.class));

        // Duplicate delivery is ignored
        stockConsumer.handleStockChanged(raw);
        verifyNoInteractions(outboxRepository);
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    @Test
    void outboxPublisherMarksSentOnSuccessAndFailedOnException() {
        OutboxEvent okEvent = new OutboxEvent(java.util.UUID.randomUUID(), "Product", "p1", CatalogTopicConstants.PRODUCT_CREATED, "{}", "c1");
        OutboxEvent errEvent = new OutboxEvent(java.util.UUID.randomUUID(), "Product", "p2", CatalogTopicConstants.PRODUCT_UPDATED, "{}", "c2");

        when(outboxRepository.findByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING, PageRequest.of(0, 50)))
                .thenReturn(List.of(okEvent, errEvent));
        when(kafkaTemplate.send(ArgumentMatchers.<ProducerRecord<String, String>>any()))
                .thenReturn(CompletableFuture.completedFuture(null))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Kafka unavailable")));

        outboxPublisher.publishPendingEvents();

        assertThat(okEvent.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(errEvent.getStatus()).isEqualTo(OutboxStatus.FAILED);
        verify(outboxRepository).save(okEvent);
        verify(outboxRepository).save(errEvent);
        verify(outboxRepository, never()).delete(any());
    }
}
