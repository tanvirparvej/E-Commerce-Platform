package com.ecommerce.inventory.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.inventory.application.command.CommitStockCommand;
import com.ecommerce.inventory.application.command.CommitStockCommandHandler;
import com.ecommerce.inventory.application.command.InitializeStockCommand;
import com.ecommerce.inventory.application.command.InitializeStockCommandHandler;
import com.ecommerce.inventory.application.command.ReleaseStockCommand;
import com.ecommerce.inventory.application.command.ReleaseStockCommandHandler;
import com.ecommerce.inventory.application.command.ReserveStockCommand;
import com.ecommerce.inventory.application.command.ReserveStockCommandHandler;
import com.ecommerce.inventory.domain.model.InventoryOutboxEvent;
import com.ecommerce.inventory.domain.repository.InventoryOutboxRepository;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryCommitCmdPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryItemQuantity;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryReleaseCmdPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryReserveCmdPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.ProductCreatedPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.ProductCreatedPayload.SkuEventSummary;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryKafkaConsumerAndOutboxTest {

    @Mock
    private InitializeStockCommandHandler initializeHandler;
    @Mock
    private ReserveStockCommandHandler reserveHandler;
    @Mock
    private CommitStockCommandHandler commitHandler;
    @Mock
    private ReleaseStockCommandHandler releaseHandler;
    @Mock
    private InventoryOutboxRepository outboxRepository;
    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private ObjectMapper objectMapper;
    private InventoryKafkaConsumer consumer;
    private InventoryOutboxPoller outboxPoller;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        consumer = new InventoryKafkaConsumer(
                objectMapper,
                initializeHandler,
                reserveHandler,
                commitHandler,
                releaseHandler
        );
        outboxPoller = new InventoryOutboxPoller(outboxRepository, kafkaTemplate);
    }

    @Test
    void consumerRoutesAllFourTopicsToCommandHandlers() throws Exception {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        String productCreatedJson = objectMapper.writeValueAsString(BaseEvent.of(
                InventoryTopicConstants.CATALOG_PRODUCT_CREATED,
                "catalog-service",
                "corr-1",
                new ProductCreatedPayload(
                        UUID.randomUUID(), "shoe", "Running Shoe", UUID.randomUUID(), null, "ACTIVE",
                        List.of(new SkuEventSummary(UUID.randomUUID(), "SHOE-42", 9900L, "USD"))
                )
        ));
        consumer.onCatalogProductCreated(productCreatedJson);
        ArgumentCaptor<InitializeStockCommand> initCaptor = ArgumentCaptor.forClass(InitializeStockCommand.class);
        verify(initializeHandler).handle(initCaptor.capture());
        assertThat(initCaptor.getValue().skus()).containsExactly("SHOE-42");

        String reserveJson = objectMapper.writeValueAsString(BaseEvent.of(
                InventoryTopicConstants.INVENTORY_RESERVE_CMD,
                "order-service",
                "corr-2",
                new InventoryReserveCmdPayload(orderId, userId, List.of(new InventoryItemQuantity("SHOE-42", 2)))
        ));
        consumer.onReserveCommand(reserveJson);
        ArgumentCaptor<ReserveStockCommand> reserveCaptor = ArgumentCaptor.forClass(ReserveStockCommand.class);
        verify(reserveHandler).handle(reserveCaptor.capture());
        assertThat(reserveCaptor.getValue().orderId()).isEqualTo(orderId);

        String commitJson = objectMapper.writeValueAsString(BaseEvent.of(
                InventoryTopicConstants.INVENTORY_COMMIT_CMD,
                "order-service",
                "corr-3",
                new InventoryCommitCmdPayload(orderId, List.of(new InventoryItemQuantity("SHOE-42", 2)))
        ));
        consumer.onCommitCommand(commitJson);
        ArgumentCaptor<CommitStockCommand> commitCaptor = ArgumentCaptor.forClass(CommitStockCommand.class);
        verify(commitHandler).handle(commitCaptor.capture());
        assertThat(commitCaptor.getValue().orderId()).isEqualTo(orderId);

        String releaseJson = objectMapper.writeValueAsString(BaseEvent.of(
                InventoryTopicConstants.INVENTORY_RELEASE_CMD,
                "order-service",
                "corr-4",
                new InventoryReleaseCmdPayload(orderId, "PAYMENT_DECLINED", List.of(new InventoryItemQuantity("SHOE-42", 2)))
        ));
        consumer.onReleaseCommand(releaseJson);
        ArgumentCaptor<ReleaseStockCommand> releaseCaptor = ArgumentCaptor.forClass(ReleaseStockCommand.class);
        verify(releaseHandler).handle(releaseCaptor.capture());
        assertThat(releaseCaptor.getValue().reason()).isEqualTo("PAYMENT_DECLINED");
    }

    @Test
    @SuppressWarnings("unchecked")
    void outboxPollerPublishesPendingEventsAndMarksSentOrFailed() {
        InventoryOutboxEvent okEvent = new InventoryOutboxEvent(
                UUID.randomUUID(), "InventoryReservation", "ord-1",
                InventoryTopicConstants.INVENTORY_RESERVED, "{\"orderId\":\"ord-1\"}", "corr-ok"
        );
        InventoryOutboxEvent failEvent = new InventoryOutboxEvent(
                UUID.randomUUID(), "InventoryItem", "SKU-1",
                InventoryTopicConstants.INVENTORY_STOCK_CHANGED, "{\"sku\":\"SKU-1\"}", "corr-fail"
        );

        when(outboxRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(okEvent, failEvent));
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture((SendResult<String, String>) null))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Kafka unavailable")));

        outboxPoller.publishPendingEvents();

        assertThat(okEvent.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(failEvent.getStatus()).isEqualTo(OutboxStatus.FAILED);

        ArgumentCaptor<ProducerRecord<String, String>> recordCaptor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate, org.mockito.Mockito.times(2)).send(recordCaptor.capture());
        ProducerRecord<String, String> firstRecord = recordCaptor.getAllValues().getFirst();
        assertThat(firstRecord.topic()).isEqualTo(InventoryTopicConstants.INVENTORY_RESERVED);
        assertThat(new String(firstRecord.headers().lastHeader(CorrelationIdConstants.HEADER_NAME).value(), StandardCharsets.UTF_8))
                .isEqualTo("corr-ok");
    }
}
