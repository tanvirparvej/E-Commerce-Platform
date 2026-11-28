package com.ecommerce.auth.infrastructure.messaging;

import com.ecommerce.auth.domain.model.AuthOutboxEvent;
import com.ecommerce.auth.domain.repository.AuthOutboxRepository;
import com.ecommerce.auth.infrastructure.config.AuthProperties;
import com.ecommerce.common.outbox.OutboxStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxPollerTest {

    @Mock
    private AuthOutboxRepository outboxRepository;
    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private ObjectMapper objectMapper;
    private OutboxPoller outboxPoller;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        AuthProperties properties = new AuthProperties();
        outboxPoller = new OutboxPoller(outboxRepository, kafkaTemplate, objectMapper, properties);
    }

    @Test
    void publishesPendingUserRegisteredEventAsBaseEventToKafka() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        AuthOutboxEvent event = new AuthOutboxEvent(
                eventId,
                "UserAuth",
                userId.toString(),
                OutboxPoller.EVENT_USER_REGISTERED,
                "{\"userId\":\"" + userId + "\",\"email\":\"test@example.com\"}",
                "corr-123"
        );

        when(outboxRepository.findByStatusOrderByCreatedAtAsc(eq(OutboxStatus.PENDING), any(Pageable.class)))
                .thenReturn(List.of(event));
        @SuppressWarnings("unchecked")
        CompletableFuture<SendResult<String, String>> future = CompletableFuture.completedFuture(mock(SendResult.class));
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(future);

        outboxPoller.publishPendingEvents();

        ArgumentCaptor<ProducerRecord<String, String>> recordCaptor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate).send(recordCaptor.capture());

        ProducerRecord<String, String> sentRecord = recordCaptor.getValue();
        assertThat(sentRecord.topic()).isEqualTo(OutboxPoller.TOPIC_USER_REGISTERED);
        assertThat(sentRecord.key()).isEqualTo(userId.toString());

        JsonNode envelope = objectMapper.readTree(sentRecord.value());
        assertThat(envelope.get("eventId").asText()).isEqualTo(eventId.toString());
        assertThat(envelope.get("eventType").asText()).isEqualTo("UserRegisteredEvent");
        assertThat(envelope.get("producer").asText()).isEqualTo("auth-service");
        assertThat(envelope.get("correlationId").asText()).isEqualTo("corr-123");
        assertThat(envelope.get("payload").get("email").asText()).isEqualTo("test@example.com");

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(event.getProcessedAt()).isNotNull();
        verify(outboxRepository).saveAll(List.of(event));
    }

    @Test
    void marksOutboxEventFailedWhenKafkaSendFails() {
        AuthOutboxEvent event = new AuthOutboxEvent(
                UUID.randomUUID(),
                "UserAuth",
                UUID.randomUUID().toString(),
                OutboxPoller.EVENT_USER_REGISTERED,
                "{\"email\":\"fail@example.com\"}",
                "corr-456"
        );

        when(outboxRepository.findByStatusOrderByCreatedAtAsc(eq(OutboxStatus.PENDING), any(Pageable.class)))
                .thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> failed = new CompletableFuture<>();
        failed.completeExceptionally(new RuntimeException("Kafka unavailable"));
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(failed);

        outboxPoller.publishPendingEvents();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(event.getProcessedAt()).isNotNull();
        verify(outboxRepository).saveAll(List.of(event));
    }
}
