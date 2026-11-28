package com.ecommerce.payment.application.command;

import com.ecommerce.common.exception.BusinessRuleException;
import com.ecommerce.payment.api.dto.WebhookAckResponse;
import com.ecommerce.payment.api.dto.WebhookEventPayload;
import com.ecommerce.payment.domain.model.Payment;
import com.ecommerce.payment.domain.model.PaymentStatus;
import com.ecommerce.payment.domain.repository.PaymentWriteRepository;
import com.ecommerce.payment.infrastructure.messaging.PaymentEventPayloads.PaymentFailedEventPayload;
import com.ecommerce.payment.infrastructure.messaging.PaymentEventPayloads.PaymentRefundedEventPayload;
import com.ecommerce.payment.infrastructure.messaging.PaymentEventPayloads.PaymentSucceededEventPayload;
import com.ecommerce.payment.infrastructure.messaging.PaymentTopicConstants;
import com.ecommerce.payment.infrastructure.security.WebhookSignatureVerifier;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

/**
 * Verifies inbound payment webhook signatures, enforces idempotency, and reconciles payment state.
 */
@Service
public class ProcessWebhookCommandHandler {

    private final WebhookSignatureVerifier signatureVerifier;
    private final ObjectMapper objectMapper;
    private final PaymentWriteRepository paymentWriteRepository;
    private final PaymentTransactionalSupport txSupport;

    public ProcessWebhookCommandHandler(
            WebhookSignatureVerifier signatureVerifier,
            ObjectMapper objectMapper,
            PaymentWriteRepository paymentWriteRepository,
            PaymentTransactionalSupport txSupport
    ) {
        this.signatureVerifier = signatureVerifier;
        this.objectMapper = objectMapper;
        this.paymentWriteRepository = paymentWriteRepository;
        this.txSupport = txSupport;
    }

    @Transactional
    public WebhookAckResponse handle(ProcessWebhookCommand command) {
        signatureVerifier.verifyOrThrow(command.provider(), command.rawPayload(), command.signatureHeader());

        WebhookEventPayload payload = parsePayload(command.rawPayload());
        UUID eventId = payload.eventId();
        String eventType = payload.eventType() != null && !payload.eventType().isBlank()
                ? payload.eventType().trim()
                : "webhook.event";

        if (!txSupport.claimEvent(eventId, "webhook." + command.provider() + "." + eventType)) {
            return new WebhookAckResponse(command.provider(), eventId, eventType, "DUPLICATE_IGNORED");
        }

        if (payload.orderId() != null) {
            paymentWriteRepository.findByOrderId(payload.orderId())
                    .ifPresent(payment -> reconcilePayment(payment, command.provider(), payload, command.correlationId()));
        }

        return new WebhookAckResponse(command.provider(), eventId, eventType, "PROCESSED");
    }

    private void reconcilePayment(
            Payment payment,
            String provider,
            WebhookEventPayload payload,
            String correlationId
    ) {
        String normalizedStatus = payload.status() != null
                ? payload.status().trim().toUpperCase(Locale.ROOT)
                : "";

        switch (normalizedStatus) {
            case "SUCCEEDED" -> {
                if (payment.getStatus() == PaymentStatus.PENDING) {
                    payment.markSucceeded(provider, payload.providerTxId());
                    Payment saved = paymentWriteRepository.save(payment);
                    txSupport.recordAuthorizationLedger(saved);
                    txSupport.enqueueOutbox(
                            saved.getOrderId(),
                            PaymentTopicConstants.PAYMENT_SUCCEEDED,
                            correlationId,
                            new PaymentSucceededEventPayload(saved.getOrderId(), saved.getId())
                    );
                }
            }
            case "FAILED" -> {
                if (payment.getStatus() == PaymentStatus.PENDING) {
                    payment.markFailed(provider, payload.reason());
                    Payment saved = paymentWriteRepository.save(payment);
                    txSupport.enqueueOutbox(
                            saved.getOrderId(),
                            PaymentTopicConstants.PAYMENT_FAILED,
                            correlationId,
                            new PaymentFailedEventPayload(saved.getOrderId(), saved.getFailureReason())
                    );
                }
            }
            case "REFUNDED" -> {
                if (payment.getStatus() == PaymentStatus.SUCCEEDED) {
                    payment.markRefunded(payload.reason());
                    Payment saved = paymentWriteRepository.save(payment);
                    txSupport.recordRefundLedger(saved, saved.getAmountCents(), payload.reason());
                    txSupport.enqueueOutbox(
                            saved.getOrderId(),
                            PaymentTopicConstants.PAYMENT_REFUNDED,
                            correlationId,
                            new PaymentRefundedEventPayload(saved.getOrderId(), saved.getId(), saved.getAmountCents())
                    );
                }
            }
            default -> {
                // Informational webhook event with no state transition required.
            }
        }
    }

    private WebhookEventPayload parsePayload(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new BusinessRuleException("INVALID_WEBHOOK_PAYLOAD", "Webhook payload must not be empty");
        }
        try {
            return objectMapper.readValue(rawPayload, WebhookEventPayload.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessRuleException("INVALID_WEBHOOK_PAYLOAD", "Malformed webhook JSON payload");
        }
    }
}
