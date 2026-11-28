package com.ecommerce.notification.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.notification.application.command.DispatchNotificationCommand;
import com.ecommerce.notification.application.command.DispatchNotificationCommandHandler;
import com.ecommerce.notification.application.command.NotificationTemplateRenderer;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.OrderCancelledPayload;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.OrderConfirmedPayload;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.PaymentFailedPayload;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.ShippingDeliveredPayload;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.ShippingDispatchedPayload;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.UserRegisteredPayload;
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
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationKafkaConsumerTest {

    @Mock
    private DispatchNotificationCommandHandler dispatchHandler;

    private ObjectMapper objectMapper;
    private NotificationKafkaConsumer consumer;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        consumer = new NotificationKafkaConsumer(
                objectMapper,
                new NotificationTemplateRenderer(),
                dispatchHandler
        );
    }

    @Test
    void handlesUserRegisteredEvent() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        BaseEvent<UserRegisteredPayload> event = new BaseEvent<>(
                eventId, "UserRegisteredEvent", 1, Instant.now(), "corr-1", "auth-service",
                new UserRegisteredPayload(userId, "alice@example.com", "Alice", "Smith")
        );

        consumer.onUserRegistered(objectMapper.writeValueAsString(event));

        DispatchNotificationCommand command = captureDispatchedCommand();
        assertThat(command.eventId()).isEqualTo(eventId);
        assertThat(command.eventType()).isEqualTo("UserRegisteredEvent");
        assertThat(command.userId()).isEqualTo(userId);
        assertThat(command.recipientEmail()).isEqualTo("alice@example.com");
        assertThat(command.templateCode()).isEqualTo("USER_REGISTERED");
        assertThat(command.subject()).contains("Welcome");
        assertThat(command.inAppBody()).contains("Alice Smith");
        assertThat(command.htmlBody()).contains("Alice Smith");
        assertThat(MDC.get(CorrelationIdConstants.MDC_KEY)).isNull();
    }

    @Test
    void handlesOrderConfirmedEvent() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        BaseEvent<OrderConfirmedPayload> event = new BaseEvent<>(
                eventId, "order.confirmed", 1, Instant.now(), "corr-2", "order-service",
                new OrderConfirmedPayload(orderId, "ORD-1001", userId, 12550L, "USD", "alice@example.com")
        );

        consumer.onOrderConfirmed(objectMapper.writeValueAsString(event));

        DispatchNotificationCommand command = captureDispatchedCommand();
        assertThat(command.eventId()).isEqualTo(eventId);
        assertThat(command.userId()).isEqualTo(userId);
        assertThat(command.recipientEmail()).isEqualTo("alice@example.com");
        assertThat(command.templateCode()).isEqualTo("ORDER_CONFIRMED");
        assertThat(command.subject()).contains("ORD-1001");
        assertThat(command.inAppBody()).contains("USD 125.50");
    }

    @Test
    void handlesOrderCancelledEvent() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        BaseEvent<OrderCancelledPayload> event = new BaseEvent<>(
                eventId, "order.cancelled", 1, Instant.now(), "corr-3", "order-service",
                new OrderCancelledPayload(orderId, "ORD-1002", userId, "Out of stock", null)
        );

        consumer.onOrderCancelled(objectMapper.writeValueAsString(event));

        DispatchNotificationCommand command = captureDispatchedCommand();
        assertThat(command.eventId()).isEqualTo(eventId);
        assertThat(command.userId()).isEqualTo(userId);
        assertThat(command.templateCode()).isEqualTo("ORDER_CANCELLED");
        assertThat(command.subject()).contains("ORD-1002");
        assertThat(command.inAppBody()).contains("Out of stock");
    }

    @Test
    void handlesPaymentFailedEvent() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        BaseEvent<PaymentFailedPayload> event = new BaseEvent<>(
                eventId, "payment.failed", 1, Instant.now(), "corr-4", "payment-service",
                new PaymentFailedPayload(orderId, "ORD-1003", userId, UUID.randomUUID(), 4999L, "USD", "Card declined", "alice@example.com")
        );

        consumer.onPaymentFailed(objectMapper.writeValueAsString(event));

        DispatchNotificationCommand command = captureDispatchedCommand();
        assertThat(command.eventId()).isEqualTo(eventId);
        assertThat(command.userId()).isEqualTo(userId);
        assertThat(command.recipientEmail()).isEqualTo("alice@example.com");
        assertThat(command.templateCode()).isEqualTo("PAYMENT_FAILED");
        assertThat(command.subject()).contains("ORD-1003");
        assertThat(command.inAppBody()).contains("Card declined");
    }

    @Test
    void handlesShippingDispatchedEvent() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        BaseEvent<ShippingDispatchedPayload> event = new BaseEvent<>(
                eventId, "shipping.dispatched", 1, Instant.now(), "corr-5", "shipping-service",
                new ShippingDispatchedPayload(orderId, userId, "UPS", "1Z999AA10123456784", null)
        );

        consumer.onShippingDispatched(objectMapper.writeValueAsString(event));

        DispatchNotificationCommand command = captureDispatchedCommand();
        assertThat(command.eventId()).isEqualTo(eventId);
        assertThat(command.userId()).isEqualTo(userId);
        assertThat(command.templateCode()).isEqualTo("SHIPPING_DISPATCHED");
        assertThat(command.inAppBody()).contains("UPS").contains("1Z999AA10123456784");
    }

    @Test
    void handlesShippingDeliveredEvent() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        BaseEvent<ShippingDeliveredPayload> event = new BaseEvent<>(
                eventId, "shipping.delivered", 1, Instant.now(), "corr-6", "shipping-service",
                new ShippingDeliveredPayload(orderId, userId, "FedEx", "TRK-998877", "alice@example.com")
        );

        consumer.onShippingDelivered(objectMapper.writeValueAsString(event));

        DispatchNotificationCommand command = captureDispatchedCommand();
        assertThat(command.eventId()).isEqualTo(eventId);
        assertThat(command.userId()).isEqualTo(userId);
        assertThat(command.recipientEmail()).isEqualTo("alice@example.com");
        assertThat(command.templateCode()).isEqualTo("SHIPPING_DELIVERED");
        assertThat(command.inAppBody()).contains("FedEx").contains("TRK-998877");
    }

    @Test
    void rejectsMalformedOrInvalidEventsAndClearsMdcOnHandlerFailure() throws Exception {
        assertThatThrownBy(() -> consumer.onOrderConfirmed("{bad-json"))
                .isInstanceOf(IllegalArgumentException.class);

        BaseEvent<OrderConfirmedPayload> missingEventId = new BaseEvent<>(
                null, "order.confirmed", 1, Instant.now(), "corr-bad", "order-service",
                new OrderConfirmedPayload(UUID.randomUUID(), "ORD-1", UUID.randomUUID(), 100L, "USD", null)
        );
        String missingEventIdJson = objectMapper.writeValueAsString(missingEventId);
        assertThatThrownBy(() -> consumer.onOrderConfirmed(missingEventIdJson))
                .isInstanceOf(IllegalArgumentException.class);

        BaseEvent<UserRegisteredPayload> missingUserId = BaseEvent.of(
                "UserRegisteredEvent", "auth-service",
                new UserRegisteredPayload(null, "alice@example.com", "Alice", "Smith")
        );
        String missingUserIdJson = objectMapper.writeValueAsString(missingUserId);
        assertThatThrownBy(() -> consumer.onUserRegistered(missingUserIdJson))
                .isInstanceOf(IllegalArgumentException.class);

        BaseEvent<OrderConfirmedPayload> validEvent = BaseEvent.of(
                "order.confirmed", "order-service",
                new OrderConfirmedPayload(UUID.randomUUID(), "ORD-2", UUID.randomUUID(), 200L, "USD", null)
        );
        doThrow(new RuntimeException("DB error")).when(dispatchHandler).handle(any());

        String validJson = objectMapper.writeValueAsString(validEvent);
        assertThatThrownBy(() -> consumer.onOrderConfirmed(validJson))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("DB error");
        assertThat(MDC.get(CorrelationIdConstants.MDC_KEY)).isNull();
    }

    private DispatchNotificationCommand captureDispatchedCommand() {
        ArgumentCaptor<DispatchNotificationCommand> captor = ArgumentCaptor.forClass(DispatchNotificationCommand.class);
        verify(dispatchHandler).handle(captor.capture());
        return captor.getValue();
    }
}
