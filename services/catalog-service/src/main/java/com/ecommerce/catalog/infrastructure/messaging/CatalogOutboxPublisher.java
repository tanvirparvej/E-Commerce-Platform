package com.ecommerce.catalog.infrastructure.messaging;

import com.ecommerce.catalog.domain.model.OutboxEvent;
import com.ecommerce.catalog.domain.repository.OutboxEventWriteRepository;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.outbox.OutboxStatus;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Polls pending outbox_events rows and publishes domain events reliably to Kafka.
 */
@Component
public class CatalogOutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(CatalogOutboxPublisher.class);

    private final OutboxEventWriteRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final int batchSize;

    public CatalogOutboxPublisher(
            OutboxEventWriteRepository outboxRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${catalog.outbox.batch-size:50}") int batchSize
    ) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${catalog.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxRepository.findByStatusOrderByCreatedAtAsc(
                OutboxStatus.PENDING,
                PageRequest.of(0, batchSize)
        );
        if (pending.isEmpty()) {
            return;
        }

        for (OutboxEvent event : pending) {
            try {
                ProducerRecord<String, String> record = new ProducerRecord<>(
                        event.getEventType(),
                        event.getAggregateId(),
                        event.getPayload()
                );
                if (event.getCorrelationId() != null && !event.getCorrelationId().isBlank()) {
                    record.headers().add(
                            CorrelationIdConstants.HEADER_NAME,
                            event.getCorrelationId().getBytes(StandardCharsets.UTF_8)
                    );
                }
                kafkaTemplate.send(record).get(5, TimeUnit.SECONDS);
                event.markSent();
                outboxRepository.save(event);
            } catch (Exception ex) {
                log.error("Failed to publish outbox event id={} type={}: {}",
                        event.getId(), event.getEventType(), ex.getMessage(), ex);
                event.markFailed();
                outboxRepository.save(event);
            }
        }
    }
}
