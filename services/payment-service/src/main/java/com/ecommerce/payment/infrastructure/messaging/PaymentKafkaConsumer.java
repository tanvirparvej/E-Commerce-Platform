package com.ecommerce.payment.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.payment.application.command.AuthorizePaymentCommand;
import com.ecommerce.payment.application.command.AuthorizePaymentCommandHandler;
import com.ecommerce.payment.application.command.RefundPaymentCommand;
import com.ecommerce.payment.application.command.RefundPaymentCommandHandler;
import com.ecommerce.payment.infrastructure.messaging.PaymentEventPayloads.PaymentAuthorizeCmdPayload;
import com.ecommerce.payment.infrastructure.messaging.PaymentEventPayloads.PaymentRefundCmdPayload;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Kafka consumer handling Saga payment authorization and refund commands from order-service.
 */
@Component
@ConditionalOnProperty(name = "payment.kafka.listener-enabled", havingValue = "true", matchIfMissing = true)
public class PaymentKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentKafkaConsumer.class);

    private final ObjectMapper objectMapper;
    private final AuthorizePaymentCommandHandler authorizeHandler;
    private final RefundPaymentCommandHandler refundHandler;

    public PaymentKafkaConsumer(
            ObjectMapper objectMapper,
            AuthorizePaymentCommandHandler authorizeHandler,
            RefundPaymentCommandHandler refundHandler
    ) {
        this.objectMapper = objectMapper;
        this.authorizeHandler = authorizeHandler;
        this.refundHandler = refundHandler;
    }

    @KafkaListener(
            topics = PaymentTopicConstants.PAYMENT_AUTHORIZE_CMD,
            groupId = "${spring.kafka.consumer.group-id:payment-service}"
    )
    public void onPaymentAuthorizeCommand(String rawMessage) {
        ParsedEnvelope<PaymentAuthorizeCmdPayload> parsed = parseEnvelope(rawMessage, PaymentAuthorizeCmdPayload.class);
        withCorrelationMdc(parsed.correlationId(), () ->
                authorizeHandler.handle(new AuthorizePaymentCommand(
                        parsed.eventId(),
                        parsed.payload().orderId(),
                        parsed.payload().userId(),
                        parsed.payload().amountCents(),
                        parsed.payload().currency(),
                        parsed.correlationId()
                ))
        );
    }

    @KafkaListener(
            topics = PaymentTopicConstants.PAYMENT_REFUND_CMD,
            groupId = "${spring.kafka.consumer.group-id:payment-service}"
    )
    public void onPaymentRefundCommand(String rawMessage) {
        ParsedEnvelope<PaymentRefundCmdPayload> parsed = parseEnvelope(rawMessage, PaymentRefundCmdPayload.class);
        withCorrelationMdc(parsed.correlationId(), () ->
                refundHandler.handle(new RefundPaymentCommand(
                        parsed.eventId(),
                        parsed.payload().orderId(),
                        parsed.payload().userId(),
                        parsed.payload().amountCents(),
                        parsed.payload().currency(),
                        parsed.payload().reason(),
                        parsed.correlationId()
                ))
        );
    }

    private <T> ParsedEnvelope<T> parseEnvelope(String rawJson, Class<T> payloadType) {
        try {
            JsonNode root = objectMapper.readTree(rawJson);
            UUID eventId = root.hasNonNull("eventId")
                    ? UUID.fromString(root.get("eventId").asText())
                    : UUID.randomUUID();
            String correlationId = root.hasNonNull("correlationId")
                    ? root.get("correlationId").asText()
                    : null;
            JsonNode payloadNode = root.has("payload") ? root.get("payload") : root;
            T payload = objectMapper.treeToValue(payloadNode, payloadType);
            return new ParsedEnvelope<>(eventId, correlationId, payload);
        } catch (Exception ex) {
            log.error("Failed to parse Kafka message into {}", payloadType.getSimpleName(), ex);
            throw new IllegalArgumentException("Invalid payment Kafka message payload", ex);
        }
    }

    private void withCorrelationMdc(String correlationId, Runnable action) {
        String previousMdc = MDC.get(CorrelationIdConstants.MDC_KEY);
        if (correlationId != null && !correlationId.isBlank()) {
            MDC.put(CorrelationIdConstants.MDC_KEY, correlationId);
        }
        try {
            action.run();
        } finally {
            if (previousMdc != null) {
                MDC.put(CorrelationIdConstants.MDC_KEY, previousMdc);
            } else {
                MDC.remove(CorrelationIdConstants.MDC_KEY);
            }
        }
    }

    private record ParsedEnvelope<T>(UUID eventId, String correlationId, T payload) {
    }
}
