package com.ecommerce.notification.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.notification.application.command.DispatchNotificationCommand;
import com.ecommerce.notification.application.command.DispatchNotificationCommandHandler;
import com.ecommerce.notification.application.command.NotificationTemplateRenderer;
import com.ecommerce.notification.application.command.NotificationTemplateRenderer.RenderedNotification;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.OrderCancelledPayload;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.OrderConfirmedPayload;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.PaymentFailedPayload;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.ShippingDeliveredPayload;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.ShippingDispatchedPayload;
import com.ecommerce.notification.infrastructure.messaging.NotificationEventPayloads.UserRegisteredPayload;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Kafka consumer listening to domain notification topics and dispatching idempotent notification commands.
 */
@Component
@ConditionalOnProperty(name = "notification.kafka.listener-enabled", havingValue = "true", matchIfMissing = true)
public class NotificationKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationKafkaConsumer.class);

    private final ObjectMapper objectMapper;
    private final NotificationTemplateRenderer templateRenderer;
    private final DispatchNotificationCommandHandler dispatchHandler;

    public NotificationKafkaConsumer(
            ObjectMapper objectMapper,
            NotificationTemplateRenderer templateRenderer,
            DispatchNotificationCommandHandler dispatchHandler
    ) {
        this.objectMapper = objectMapper;
        this.templateRenderer = templateRenderer;
        this.dispatchHandler = dispatchHandler;
    }

    @KafkaListener(
            topics = "${notification.kafka.topics.user-registered:auth.user.registered}",
            groupId = "${spring.application.name:notification-service}"
    )
    public void onUserRegistered(String rawMessage) {
        processMessage(rawMessage, UserRegisteredPayload.class, "UserRegisteredEvent", (event, payload) -> {
            if (payload.userId() == null) {
                throw new IllegalArgumentException("auth.user.registered payload userId must not be null");
            }
            RenderedNotification rendered = templateRenderer.renderUserRegistered(
                    payload.email(), payload.firstName(), payload.lastName()
            );
            return toCommand(event, "UserRegisteredEvent", payload.userId(), payload.email(), rendered);
        });
    }

    @KafkaListener(
            topics = "${notification.kafka.topics.order-confirmed:order.confirmed}",
            groupId = "${spring.application.name:notification-service}"
    )
    public void onOrderConfirmed(String rawMessage) {
        processMessage(rawMessage, OrderConfirmedPayload.class, "order.confirmed", (event, payload) -> {
            RenderedNotification rendered = templateRenderer.renderOrderConfirmed(
                    payload.orderId(), payload.orderNumber(), payload.totalCents(), payload.currency()
            );
            return toCommand(event, "order.confirmed", payload.userId(), payload.email(), rendered);
        });
    }

    @KafkaListener(
            topics = "${notification.kafka.topics.order-cancelled:order.cancelled}",
            groupId = "${spring.application.name:notification-service}"
    )
    public void onOrderCancelled(String rawMessage) {
        processMessage(rawMessage, OrderCancelledPayload.class, "order.cancelled", (event, payload) -> {
            RenderedNotification rendered = templateRenderer.renderOrderCancelled(
                    payload.orderId(), payload.orderNumber(), payload.reason()
            );
            return toCommand(event, "order.cancelled", payload.userId(), payload.email(), rendered);
        });
    }

    @KafkaListener(
            topics = "${notification.kafka.topics.payment-failed:payment.failed}",
            groupId = "${spring.application.name:notification-service}"
    )
    public void onPaymentFailed(String rawMessage) {
        processMessage(rawMessage, PaymentFailedPayload.class, "payment.failed", (event, payload) -> {
            RenderedNotification rendered = templateRenderer.renderPaymentFailed(
                    payload.orderId(), payload.orderNumber(), payload.reason()
            );
            return toCommand(event, "payment.failed", payload.userId(), payload.email(), rendered);
        });
    }

    @KafkaListener(
            topics = "${notification.kafka.topics.shipping-dispatched:shipping.dispatched}",
            groupId = "${spring.application.name:notification-service}"
    )
    public void onShippingDispatched(String rawMessage) {
        processMessage(rawMessage, ShippingDispatchedPayload.class, "shipping.dispatched", (event, payload) -> {
            RenderedNotification rendered = templateRenderer.renderShippingDispatched(
                    payload.orderId(), payload.trackingNumber(), payload.carrier()
            );
            return toCommand(event, "shipping.dispatched", payload.userId(), payload.email(), rendered);
        });
    }

    @KafkaListener(
            topics = "${notification.kafka.topics.shipping-delivered:shipping.delivered}",
            groupId = "${spring.application.name:notification-service}"
    )
    public void onShippingDelivered(String rawMessage) {
        processMessage(rawMessage, ShippingDeliveredPayload.class, "shipping.delivered", (event, payload) -> {
            RenderedNotification rendered = templateRenderer.renderShippingDelivered(
                    payload.orderId(), payload.trackingNumber(), payload.carrier()
            );
            return toCommand(event, "shipping.delivered", payload.userId(), payload.email(), rendered);
        });
    }

    private <P> void processMessage(
            String rawMessage,
            Class<P> payloadClass,
            String defaultEventType,
            CommandMapper<P> mapper
    ) {
        BaseEvent<P> event = deserialize(rawMessage, payloadClass, defaultEventType);
        if (event.eventId() == null || event.payload() == null) {
            throw new IllegalArgumentException(defaultEventType + " eventId and payload must not be null");
        }

        String correlationId = CorrelationIdConstants.getOrGenerate(event.correlationId());
        MDC.put(CorrelationIdConstants.MDC_KEY, correlationId);
        try {
            DispatchNotificationCommand command = mapper.map(event, event.payload());
            dispatchHandler.handle(command);
        } finally {
            MDC.remove(CorrelationIdConstants.MDC_KEY);
        }
    }

    private <P> BaseEvent<P> deserialize(String rawMessage, Class<P> payloadClass, String eventLabel) {
        try {
            JavaType type = objectMapper.getTypeFactory().constructParametricType(BaseEvent.class, payloadClass);
            BaseEvent<P> event = objectMapper.readValue(rawMessage, type);
            if (event == null) {
                throw new IllegalArgumentException("Deserialized " + eventLabel + " event is null");
            }
            return event;
        } catch (JsonProcessingException ex) {
            log.error("Failed to deserialize {} Kafka message", eventLabel, ex);
            throw new IllegalArgumentException("Failed to deserialize " + eventLabel + " event payload", ex);
        }
    }

    private static DispatchNotificationCommand toCommand(
            BaseEvent<?> event,
            String defaultEventType,
            UUID userId,
            String recipientEmail,
            RenderedNotification rendered
    ) {
        String eventType = (event.eventType() == null || event.eventType().isBlank())
                ? defaultEventType
                : event.eventType();
        return new DispatchNotificationCommand(
                event.eventId(),
                eventType,
                userId,
                recipientEmail,
                rendered.templateCode(),
                rendered.subject(),
                rendered.inAppBody(),
                rendered.htmlBody()
        );
    }

    @FunctionalInterface
    private interface CommandMapper<P> {
        DispatchNotificationCommand map(BaseEvent<P> event, P payload);
    }
}
