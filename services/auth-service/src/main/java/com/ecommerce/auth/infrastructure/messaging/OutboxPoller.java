package com.ecommerce.auth.infrastructure.messaging;

import com.ecommerce.auth.domain.model.AuthOutboxEvent;
import com.ecommerce.auth.domain.repository.AuthOutboxRepository;
import com.ecommerce.auth.infrastructure.config.AuthProperties;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.common.outbox.OutboxStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Polls pending transactional outbox rows and publishes BaseEvent envelopes to Kafka.
 */
@Component
public class OutboxPoller {

    public static final String TOPIC_USER_REGISTERED = "auth.user.registered";
    public static final String EVENT_USER_REGISTERED = "UserRegisteredEvent";
    private static final String PRODUCER_NAME = "auth-service";

    private static final Logger log = LoggerFactory.getLogger(OutboxPoller.class);

    private final AuthOutboxRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final AuthProperties authProperties;

    public OutboxPoller(
            AuthOutboxRepository outboxRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            AuthProperties authProperties
    ) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.authProperties = authProperties;
    }

    @Scheduled(fixedDelayString = "${auth.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        int batchSize = Math.max(1, authProperties.getOutbox().getBatchSize());
        List<AuthOutboxEvent> pending = outboxRepository.findByStatusOrderByCreatedAtAsc(
                OutboxStatus.PENDING,
                PageRequest.of(0, batchSize)
        );
        if (pending.isEmpty()) {
            return;
        }

        for (AuthOutboxEvent event : pending) {
            publishSingle(event);
        }
        outboxRepository.saveAll(pending);
    }

    private void publishSingle(AuthOutboxEvent event) {
        try {
            String topic = resolveTopic(event.getEventType());
            JsonNode payloadNode = objectMapper.readTree(event.getPayload());
            String correlationId = CorrelationIdConstants.getOrGenerate(event.getCorrelationId());

            BaseEvent<JsonNode> envelope = new BaseEvent<>(
                    event.getId(),
                    event.getEventType(),
                    1,
                    event.getCreatedAt(),
                    correlationId,
                    PRODUCER_NAME,
                    payloadNode
            );

            String serializedEnvelope = objectMapper.writeValueAsString(envelope);
            ProducerRecord<String, String> record = new ProducerRecord<>(
                    topic,
                    event.getAggregateId(),
                    serializedEnvelope
            );
            record.headers().add(
                    CorrelationIdConstants.HEADER_NAME,
                    correlationId.getBytes(StandardCharsets.UTF_8)
            );

            kafkaTemplate.send(record).get(5, TimeUnit.SECONDS);
            event.markSent();
        } catch (Exception ex) {
            log.error("Failed to publish outbox event id={} type={}", event.getId(), event.getEventType(), ex);
            event.markFailed();
        }
    }

    private static String resolveTopic(String eventType) {
        if (EVENT_USER_REGISTERED.equals(eventType)) {
            return TOPIC_USER_REGISTERED;
        }
        throw new IllegalArgumentException("Unsupported outbox eventType: " + eventType);
    }
}
