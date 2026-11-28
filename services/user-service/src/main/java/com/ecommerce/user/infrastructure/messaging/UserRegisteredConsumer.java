package com.ecommerce.user.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.user.application.command.ProvisionUserProfileCommand;
import com.ecommerce.user.application.command.ProvisionUserProfileCommandHandler;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Kafka consumer listening to {@code auth.user.registered} and dispatching idempotent profile provisioning.
 */
@Component
@ConditionalOnProperty(name = "user.kafka.listener-enabled", havingValue = "true", matchIfMissing = true)
public class UserRegisteredConsumer {

    private static final Logger log = LoggerFactory.getLogger(UserRegisteredConsumer.class);
    private static final String DEFAULT_EVENT_TYPE = "UserRegisteredEvent";
    private static final TypeReference<BaseEvent<UserRegisteredPayload>> EVENT_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;
    private final ProvisionUserProfileCommandHandler provisionUserProfileCommandHandler;

    public UserRegisteredConsumer(
            ObjectMapper objectMapper,
            ProvisionUserProfileCommandHandler provisionUserProfileCommandHandler
    ) {
        this.objectMapper = objectMapper;
        this.provisionUserProfileCommandHandler = provisionUserProfileCommandHandler;
    }

    @KafkaListener(
            topics = "${user.kafka.topics.user-registered:auth.user.registered}",
            groupId = "${spring.application.name:user-service}"
    )
    public void onUserRegistered(String rawMessage) {
        BaseEvent<UserRegisteredPayload> event;
        try {
            event = objectMapper.readValue(rawMessage, EVENT_TYPE);
        } catch (JsonProcessingException ex) {
            log.error("Failed to deserialize auth.user.registered message", ex);
            throw new IllegalArgumentException("Failed to deserialize auth.user.registered event payload", ex);
        }
        handleUserRegistered(event);
    }

    public void handleUserRegistered(BaseEvent<UserRegisteredPayload> event) {
        if (event == null || event.eventId() == null) {
            throw new IllegalArgumentException("auth.user.registered event and eventId must not be null");
        }
        UserRegisteredPayload payload = event.payload();
        if (payload == null || payload.userId() == null || payload.email() == null || payload.email().isBlank()) {
            throw new IllegalArgumentException("auth.user.registered payload, userId, and email must not be blank");
        }

        String eventType = (event.eventType() == null || event.eventType().isBlank())
                ? DEFAULT_EVENT_TYPE
                : event.eventType();
        String correlationId = CorrelationIdConstants.getOrGenerate(event.correlationId());

        MDC.put(CorrelationIdConstants.MDC_KEY, correlationId);
        try {
            provisionUserProfileCommandHandler.handle(new ProvisionUserProfileCommand(
                    event.eventId(),
                    eventType,
                    payload.userId(),
                    payload.email(),
                    payload.firstName(),
                    payload.lastName()
            ));
        } finally {
            MDC.remove(CorrelationIdConstants.MDC_KEY);
        }
    }
}
