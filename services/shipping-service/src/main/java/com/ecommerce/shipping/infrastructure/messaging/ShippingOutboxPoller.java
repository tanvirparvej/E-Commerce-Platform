package com.ecommerce.shipping.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.shipping.domain.model.ShippingOutboxEvent;
import com.ecommerce.shipping.domain.repository.ShippingOutboxRepository;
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
@ConditionalOnProperty(name = "shipping.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class ShippingOutboxPoller {

    private static final Logger log = LoggerFactory.getLogger(ShippingOutboxPoller.class);

    private final ShippingOutboxRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public ShippingOutboxPoller(
            ShippingOutboxRepository outboxRepository,
            KafkaTemplate<String, String> kafkaTemplate
    ) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelayString = "${shipping.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<ShippingOutboxEvent> pending = outboxRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        for (ShippingOutboxEvent event : pending) {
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
                log.error("Failed publishing shipping outbox event id={} type={}", event.getId(), event.getEventType(), ex);
                event.markFailed();
                outboxRepository.save(event);
            }
        }
    }
}
