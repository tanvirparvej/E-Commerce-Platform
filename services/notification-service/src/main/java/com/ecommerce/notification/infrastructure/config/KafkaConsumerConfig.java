package com.ecommerce.notification.infrastructure.config;

import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

/**
 * Kafka consumer error handling configuration with 3 exponential backoff retries
 * and Dead-Letter Queue publishing to {@code <topic>.dlq}.
 */
@Configuration
public class KafkaConsumerConfig {

    public static final int MAX_RETRIES = 3;
    public static final long INITIAL_INTERVAL_MS = 500L;
    public static final double BACKOFF_MULTIPLIER = 2.0;
    public static final long MAX_INTERVAL_MS = 4000L;

    @Bean
    public DeadLetterPublishingRecoverer deadLetterPublishingRecoverer(KafkaOperations<?, ?> kafkaOperations) {
        return new DeadLetterPublishingRecoverer(
                kafkaOperations,
                (record, ex) -> new TopicPartition(record.topic() + ".dlq", -1)
        );
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(DeadLetterPublishingRecoverer recoverer) {
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(MAX_RETRIES);
        backOff.setInitialInterval(INITIAL_INTERVAL_MS);
        backOff.setMultiplier(BACKOFF_MULTIPLIER);
        backOff.setMaxInterval(MAX_INTERVAL_MS);
        return new DefaultErrorHandler(recoverer, backOff);
    }
}
