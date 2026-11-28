package com.ecommerce.order.infrastructure.messaging;

import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.order.domain.model.OrderOutboxEvent;
import com.ecommerce.order.domain.repository.OrderOutboxRepository;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderOutboxPollerTest {

    @Mock
    private OrderOutboxRepository outboxRepository;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    @SuppressWarnings("unchecked")
    void publishesPendingEventsAndMarksSent() {
        OrderOutboxEvent event = OrderOutboxEvent.create(
                UUID.randomUUID().toString(),
                "inventory.reserve.cmd",
                "{\"payload\":{}}",
                "corr-outbox-1"
        );
        when(outboxRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> future = CompletableFuture.completedFuture(null);
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(future);

        OrderOutboxPoller poller = new OrderOutboxPoller(outboxRepository, kafkaTemplate);
        poller.publishPendingEvents();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(event.getProcessedAt()).isNotNull();
        verify(outboxRepository).save(event);
    }

    @Test
    @SuppressWarnings("unchecked")
    void marksFailedWhenKafkaSendFails() {
        OrderOutboxEvent event = OrderOutboxEvent.create(
                UUID.randomUUID().toString(),
                "order.created",
                "{\"payload\":{}}",
                "corr-outbox-2"
        );
        when(outboxRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("Kafka unavailable"));
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(failedFuture);

        OrderOutboxPoller poller = new OrderOutboxPoller(outboxRepository, kafkaTemplate);
        poller.publishPendingEvents();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        verify(outboxRepository).save(event);
    }
}
