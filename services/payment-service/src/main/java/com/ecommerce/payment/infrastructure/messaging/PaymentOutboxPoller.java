package com.ecommerce.payment.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.payment.domain.model.PaymentOutboxEvent;
import com.ecommerce.payment.domain.repository.PaymentOutboxRepository;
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
 * Polls {@code outbox_events} for PENDING payment domain events and publishes them reliably to Kafka.
 */
@Component
@ConditionalOnProperty(name = "payment.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class PaymentOutboxPoller {

    private static final Logger log = LoggerFactory.getLogger(PaymentOutboxPoller.class);

    private final PaymentOutboxRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public PaymentOutboxPoller(
            PaymentOutboxRepository outboxRepository,
            KafkaTemplate<String, String> kafkaTemplate
    ) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelayString = "${payment.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<PaymentOutboxEvent> pending = outboxRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        for (PaymentOutboxEvent event : pending) {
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
                log.error("Failed publishing payment outbox event id={} type={}", event.getId(), event.getEventType(), ex);
                event.markFailed();
                outboxRepository.save(event);
            }
        }
    }
}
