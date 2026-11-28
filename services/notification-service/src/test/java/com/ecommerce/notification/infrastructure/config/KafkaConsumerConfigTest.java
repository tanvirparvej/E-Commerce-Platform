package com.ecommerce.notification.infrastructure.config;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KafkaConsumerConfigTest {

    @Mock
    private KafkaOperations<Object, Object> kafkaOperations;

    @Test
    void configuresThreeExponentialBackoffRetriesAndDlqTopicRouting() {
        KafkaConsumerConfig config = new KafkaConsumerConfig();
        DeadLetterPublishingRecoverer recoverer = config.deadLetterPublishingRecoverer(kafkaOperations);
        DefaultErrorHandler errorHandler = config.kafkaErrorHandler(recoverer);

        assertThat(errorHandler).isNotNull();
        Object failureTracker = ReflectionTestUtils.getField(errorHandler, "failureTracker");
        Object backOff = ReflectionTestUtils.getField(failureTracker, "backOff");
        assertThat(backOff).isInstanceOf(ExponentialBackOffWithMaxRetries.class);

        ExponentialBackOffWithMaxRetries exponentialBackOff = (ExponentialBackOffWithMaxRetries) backOff;
        assertThat(exponentialBackOff.getMaxRetries()).isEqualTo(3);
        assertThat(exponentialBackOff.getInitialInterval()).isEqualTo(500L);
        assertThat(exponentialBackOff.getMultiplier()).isEqualTo(2.0);
        assertThat(exponentialBackOff.getMaxInterval()).isEqualTo(4000L);

        when(kafkaOperations.send(ArgumentMatchers.<ProducerRecord<Object, Object>>any()))
                .thenReturn(CompletableFuture.completedFuture(null));
        ConsumerRecord<String, String> failedRecord = new ConsumerRecord<>("order.confirmed", 2, 15L, "order-1", "{}");
        recoverer.accept(failedRecord, new RuntimeException("Poison message"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<ProducerRecord<Object, Object>> producerCaptor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaOperations).send(producerCaptor.capture());
        assertThat(producerCaptor.getValue().topic()).isEqualTo("order.confirmed.dlq");
        assertThat(producerCaptor.getValue().partition()).isNull();
        assertThat(producerCaptor.getValue().key()).isEqualTo("order-1");
        assertThat(producerCaptor.getValue().value()).isEqualTo("{}");
    }
}
