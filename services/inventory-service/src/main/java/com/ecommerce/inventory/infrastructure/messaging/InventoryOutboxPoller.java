package com.ecommerce.inventory.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.inventory.domain.model.InventoryOutboxEvent;
import com.ecommerce.inventory.domain.repository.InventoryOutboxRepository;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Polls {@code outbox_events} for PENDING records and publishes them reliably to Kafka.
 */
@Component
@ConditionalOnProperty(name = "inventory.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class InventoryOutboxPoller {

    private static final Logger log = LoggerFactory.getLogger(InventoryOutboxPoller.class);

    private final InventoryOutboxRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public InventoryOutboxPoller(
            InventoryOutboxRepository outboxRepository,
            KafkaTemplate<String, String> kafkaTemplate
    ) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelayString = "${inventory.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<InventoryOutboxEvent> pending = outboxRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        for (InventoryOutboxEvent event : pending) {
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
                log.error("Failed publishing inventory outbox event id={} type={}", event.getId(), event.getEventType(), ex);
                event.markFailed();
                outboxRepository.save(event);
            }
        }
    }
}
