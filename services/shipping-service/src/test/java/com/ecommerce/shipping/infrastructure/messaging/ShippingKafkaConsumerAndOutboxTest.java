package com.ecommerce.shipping.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.shipping.application.command.CreateShipmentCommand;
import com.ecommerce.shipping.application.command.CreateShipmentCommandHandler;
import com.ecommerce.shipping.domain.model.ShippingOutboxEvent;
import com.ecommerce.shipping.domain.repository.ShippingOutboxRepository;
import com.ecommerce.shipping.infrastructure.messaging.ShippingEventPayloads.ShippingCreateCmdPayload;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShippingKafkaConsumerAndOutboxTest {

    @Mock
    private CreateShipmentCommandHandler createShipmentCommandHandler;
    @Mock
    private ShippingOutboxRepository outboxRepository;
    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private ObjectMapper objectMapper;
    private ShippingKafkaConsumer consumer;
    private ShippingOutboxPoller outboxPoller;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        consumer = new ShippingKafkaConsumer(objectMapper, createShipmentCommandHandler);
        outboxPoller = new ShippingOutboxPoller(outboxRepository, kafkaTemplate);
    }

    @Test
    void consumerParsesShippingCreateCmdEnvelopeAndDispatchesCommand() throws Exception {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        BaseEvent<ShippingCreateCmdPayload> envelope = BaseEvent.of(
                ShippingTopicConstants.SHIPPING_CREATE_CMD,
                "order-service",
                "corr-create-1",
                new ShippingCreateCmdPayload(orderId, userId, "{\"city\":\"Seattle\"}")
        );

        consumer.onCreateShipmentCommand(objectMapper.writeValueAsString(envelope));

        ArgumentCaptor<CreateShipmentCommand> captor = ArgumentCaptor.forClass(CreateShipmentCommand.class);
        verify(createShipmentCommandHandler).handle(captor.capture());
        CreateShipmentCommand cmd = captor.getValue();
        assertThat(cmd.eventId()).isEqualTo(envelope.eventId());
        assertThat(cmd.orderId()).isEqualTo(orderId);
        assertThat(cmd.userId()).isEqualTo(userId);
        assertThat(cmd.shippingAddressJson()).isEqualTo("{\"city\":\"Seattle\"}");
        assertThat(cmd.correlationId()).isEqualTo("corr-create-1");
        assertThat(MDC.get(CorrelationIdConstants.MDC_KEY)).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void outboxPollerPublishesPendingEventsWithCorrelationHeaderAndUpdatesStatus() {
        ShippingOutboxEvent okEvent = new ShippingOutboxEvent(
                UUID.randomUUID(),
                "Shipment",
                "ord-1",
                ShippingTopicConstants.SHIPPING_DISPATCHED,
                "{\"orderId\":\"ord-1\",\"trackingNumber\":\"TRK-1\"}",
                "corr-ok"
        );
        ShippingOutboxEvent failEvent = new ShippingOutboxEvent(
                UUID.randomUUID(),
                "Shipment",
                "ord-2",
                ShippingTopicConstants.SHIPPING_DELIVERED,
                "{\"orderId\":\"ord-2\",\"trackingNumber\":\"TRK-2\"}",
                "corr-fail"
        );

        when(outboxRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(okEvent, failEvent));
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture((SendResult<String, String>) null))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Kafka broker down")));

        outboxPoller.publishPendingEvents();

        assertThat(okEvent.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(okEvent.getProcessedAt()).isNotNull();
        assertThat(failEvent.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(failEvent.getProcessedAt()).isNotNull();

        ArgumentCaptor<ProducerRecord<String, String>> recordCaptor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate, times(2)).send(recordCaptor.capture());
        ProducerRecord<String, String> sent = recordCaptor.getAllValues().getFirst();
        assertThat(sent.topic()).isEqualTo(ShippingTopicConstants.SHIPPING_DISPATCHED);
        assertThat(sent.key()).isEqualTo("ord-1");
        assertThat(new String(sent.headers().lastHeader(CorrelationIdConstants.HEADER_NAME).value(), StandardCharsets.UTF_8))
                .isEqualTo("corr-ok");
    }
}
