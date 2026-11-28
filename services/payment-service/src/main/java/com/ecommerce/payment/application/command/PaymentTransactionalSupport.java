package com.ecommerce.payment.application.command;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.payment.domain.model.LedgerEntryType;
import com.ecommerce.payment.domain.model.Payment;
import com.ecommerce.payment.domain.model.PaymentLedgerEntry;
import com.ecommerce.payment.domain.model.PaymentOutboxEvent;
import com.ecommerce.payment.domain.model.ProcessedEvent;
import com.ecommerce.payment.domain.repository.PaymentLedgerRepository;
import com.ecommerce.payment.domain.repository.PaymentOutboxRepository;
import com.ecommerce.payment.domain.repository.ProcessedEventRepository;
import com.ecommerce.payment.infrastructure.messaging.PaymentTopicConstants;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Shared transactional helpers for idempotency claiming, double-entry ledger posting, and outbox enqueuing.
 */
@Component
public class PaymentTransactionalSupport {

    public static final String ACCOUNT_CUSTOMER_CLEARING = "CUSTOMER_CLEARING";
    public static final String ACCOUNT_MERCHANT_SETTLEMENT = "MERCHANT_SETTLEMENT";
    public static final String ACCOUNT_CUSTOMER_REFUND = "CUSTOMER_REFUND";

    private final ProcessedEventRepository processedEventRepository;
    private final PaymentLedgerRepository paymentLedgerRepository;
    private final PaymentOutboxRepository paymentOutboxRepository;
    private final ObjectMapper objectMapper;

    public PaymentTransactionalSupport(
            ProcessedEventRepository processedEventRepository,
            PaymentLedgerRepository paymentLedgerRepository,
            PaymentOutboxRepository paymentOutboxRepository,
            ObjectMapper objectMapper
    ) {
        this.processedEventRepository = processedEventRepository;
        this.paymentLedgerRepository = paymentLedgerRepository;
        this.paymentOutboxRepository = paymentOutboxRepository;
        this.objectMapper = objectMapper;
    }

    public boolean claimEvent(UUID eventId, String eventType) {
        if (eventId == null) {
            return true;
        }
        if (processedEventRepository.existsById(eventId)) {
            return false;
        }
        processedEventRepository.save(new ProcessedEvent(eventId, eventType));
        return true;
    }

    public void recordAuthorizationLedger(Payment payment) {
        if (payment.getAmountCents() <= 0) {
            return;
        }
        List<PaymentLedgerEntry> entries = List.of(
                new PaymentLedgerEntry(
                        payment.getId(),
                        LedgerEntryType.DEBIT,
                        ACCOUNT_CUSTOMER_CLEARING,
                        payment.getAmountCents(),
                        payment.getCurrency(),
                        "Authorized charge for order " + payment.getOrderId()
                ),
                new PaymentLedgerEntry(
                        payment.getId(),
                        LedgerEntryType.CREDIT,
                        ACCOUNT_MERCHANT_SETTLEMENT,
                        payment.getAmountCents(),
                        payment.getCurrency(),
                        "Settlement credit for order " + payment.getOrderId()
                )
        );
        paymentLedgerRepository.saveAll(entries);
    }

    public void recordRefundLedger(Payment payment, long amountCents, String reason) {
        if (amountCents <= 0) {
            return;
        }
        String suffix = (reason != null && !reason.isBlank()) ? " (" + reason.trim() + ")" : "";
        List<PaymentLedgerEntry> entries = List.of(
                new PaymentLedgerEntry(
                        payment.getId(),
                        LedgerEntryType.REFUND,
                        ACCOUNT_MERCHANT_SETTLEMENT,
                        amountCents,
                        payment.getCurrency(),
                        "Refund debit for order " + payment.getOrderId() + suffix
                ),
                new PaymentLedgerEntry(
                        payment.getId(),
                        LedgerEntryType.CREDIT,
                        ACCOUNT_CUSTOMER_REFUND,
                        amountCents,
                        payment.getCurrency(),
                        "Refund credit to customer for order " + payment.getOrderId() + suffix
                )
        );
        paymentLedgerRepository.saveAll(entries);
    }

    public <T> void enqueueOutbox(UUID orderId, String eventType, String correlationId, T payload) {
        String resolvedCorrelation = CorrelationIdConstants.getOrGenerate(correlationId);
        BaseEvent<T> envelope = BaseEvent.of(eventType, PaymentTopicConstants.PRODUCER, resolvedCorrelation, payload);
        String jsonPayload;
        try {
            jsonPayload = objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize payment outbox event", ex);
        }
        PaymentOutboxEvent outboxEvent = new PaymentOutboxEvent(
                envelope.eventId(),
                "Payment",
                orderId.toString(),
                eventType,
                jsonPayload,
                envelope.correlationId()
        );
        paymentOutboxRepository.save(outboxEvent);
    }
}
