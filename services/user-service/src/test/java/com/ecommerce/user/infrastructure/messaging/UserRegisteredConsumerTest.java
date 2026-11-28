package com.ecommerce.user.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.user.application.command.ProvisionUserProfileCommand;
import com.ecommerce.user.application.command.ProvisionUserProfileCommandHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UserRegisteredConsumerTest {

    @Mock
    private ProvisionUserProfileCommandHandler provisionUserProfileCommandHandler;

    private ObjectMapper objectMapper;
    private UserRegisteredConsumer consumer;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        consumer = new UserRegisteredConsumer(objectMapper, provisionUserProfileCommandHandler);
    }

    @Test
    void deserializesEnvelopeAndDispatchesProvisionCommandIdempotently() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        BaseEvent<UserRegisteredPayload> event = new BaseEvent<>(
                eventId,
                "UserRegisteredEvent",
                1,
                Instant.now(),
                "corr-user-1",
                "auth-service",
                new UserRegisteredPayload(userId, "bob@example.com", "Bob", "Builder")
        );
        String rawJson = objectMapper.writeValueAsString(event);

        consumer.onUserRegistered(rawJson);
        consumer.onUserRegistered(rawJson);

        ArgumentCaptor<ProvisionUserProfileCommand> captor = ArgumentCaptor.forClass(ProvisionUserProfileCommand.class);
        verify(provisionUserProfileCommandHandler, times(2)).handle(captor.capture());

        ProvisionUserProfileCommand dispatched = captor.getValue();
        assertThat(dispatched.eventId()).isEqualTo(eventId);
        assertThat(dispatched.eventType()).isEqualTo("UserRegisteredEvent");
        assertThat(dispatched.userId()).isEqualTo(userId);
        assertThat(dispatched.email()).isEqualTo("bob@example.com");
        assertThat(dispatched.firstName()).isEqualTo("Bob");
        assertThat(dispatched.lastName()).isEqualTo("Builder");
        assertThat(MDC.get(CorrelationIdConstants.MDC_KEY)).isNull();
    }

    @Test
    void defaultsBlankEventTypeAndClearsMdcWhenHandlerFails() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        BaseEvent<UserRegisteredPayload> event = new BaseEvent<>(
                eventId,
                " ",
                1,
                Instant.now(),
                "corr-fail-1",
                "auth-service",
                new UserRegisteredPayload(userId, "bob@example.com", "Bob", "Builder")
        );

        doThrow(new RuntimeException("DB unavailable"))
                .when(provisionUserProfileCommandHandler).handle(any());

        assertThatThrownBy(() -> consumer.handleUserRegistered(event))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("DB unavailable");

        ArgumentCaptor<ProvisionUserProfileCommand> captor = ArgumentCaptor.forClass(ProvisionUserProfileCommand.class);
        verify(provisionUserProfileCommandHandler).handle(captor.capture());
        assertThat(captor.getValue().eventType()).isEqualTo("UserRegisteredEvent");
        assertThat(MDC.get(CorrelationIdConstants.MDC_KEY)).isNull();
    }

    @Test
    void rejectsMalformedJsonAndIncompleteEvents() {
        assertThatThrownBy(() -> consumer.onUserRegistered("{not-valid-json"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> consumer.handleUserRegistered(null))
                .isInstanceOf(IllegalArgumentException.class);

        BaseEvent<UserRegisteredPayload> missingEventId = new BaseEvent<>(
                null, "UserRegisteredEvent", 1, Instant.now(), "corr", "auth-service",
                new UserRegisteredPayload(UUID.randomUUID(), "bob@example.com", "Bob", "Builder")
        );
        assertThatThrownBy(() -> consumer.handleUserRegistered(missingEventId))
                .isInstanceOf(IllegalArgumentException.class);

        BaseEvent<UserRegisteredPayload> missingUserId = BaseEvent.of(
                "UserRegisteredEvent", "auth-service",
                new UserRegisteredPayload(null, "bob@example.com", "Bob", "Builder")
        );
        assertThatThrownBy(() -> consumer.handleUserRegistered(missingUserId))
                .isInstanceOf(IllegalArgumentException.class);

        BaseEvent<UserRegisteredPayload> blankEmail = BaseEvent.of(
                "UserRegisteredEvent", "auth-service",
                new UserRegisteredPayload(UUID.randomUUID(), "  ", "Bob", "Builder")
        );
        assertThatThrownBy(() -> consumer.handleUserRegistered(blankEmail))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
