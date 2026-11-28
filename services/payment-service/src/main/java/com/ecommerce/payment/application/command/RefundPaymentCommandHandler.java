package com.ecommerce.payment.application.command;

import com.ecommerce.payment.application.port.PaymentGatewayAdapter;
import com.ecommerce.payment.application.port.PaymentGatewayAdapter.GatewayRefundRequest;
import com.ecommerce.payment.application.port.PaymentGatewayAdapter.GatewayRefundResult;
import com.ecommerce.payment.domain.exception.InvalidPaymentStateException;
import com.ecommerce.payment.domain.exception.PaymentNotFoundException;
import com.ecommerce.payment.domain.model.Payment;
import com.ecommerce.payment.domain.model.PaymentStatus;
import com.ecommerce.payment.domain.repository.PaymentWriteRepository;
import com.ecommerce.payment.infrastructure.messaging.PaymentEventPayloads.PaymentRefundedEventPayload;
import com.ecommerce.payment.infrastructure.messaging.PaymentTopicConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles idempotent payment refunds, double-entry refund ledger posting, and outbox event emission.
 */
@Service
public class RefundPaymentCommandHandler {

    private static final Logger log = LoggerFactory.getLogger(RefundPaymentCommandHandler.class);

    private final PaymentWriteRepository paymentWriteRepository;
    private final PaymentGatewayAdapter paymentGatewayAdapter;
    private final PaymentTransactionalSupport txSupport;

    public RefundPaymentCommandHandler(
            PaymentWriteRepository paymentWriteRepository,
            PaymentGatewayAdapter paymentGatewayAdapter,
            PaymentTransactionalSupport txSupport
    ) {
        this.paymentWriteRepository = paymentWriteRepository;
        this.paymentGatewayAdapter = paymentGatewayAdapter;
        this.txSupport = txSupport;
    }

    @Transactional
    public Payment handle(RefundPaymentCommand command) {
        if (!txSupport.claimEvent(command.eventId(), PaymentTopicConstants.PAYMENT_REFUND_CMD)) {
            log.debug("Skipping duplicate payment.refund.cmd eventId={}", command.eventId());
            return paymentWriteRepository.findByOrderId(command.orderId())
                    .orElseThrow(() -> new PaymentNotFoundException(command.orderId()));
        }

        Payment payment = paymentWriteRepository.findByOrderId(command.orderId())
                .orElseThrow(() -> new PaymentNotFoundException(command.orderId()));

        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            log.info("Idempotent hit: payment already refunded for orderId={}", command.orderId());
            return payment;
        }
        if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
            throw new InvalidPaymentStateException(
                    "INVALID_PAYMENT_REFUND",
                    "Cannot refund payment for order " + command.orderId() + " in status " + payment.getStatus()
            );
        }

        long refundAmount = command.amountCents() > 0 ? command.amountCents() : payment.getAmountCents();
        if (refundAmount > payment.getAmountCents()) {
            throw new InvalidPaymentStateException(
                    "REFUND_EXCEEDS_PAYMENT",
                    "Refund amount " + refundAmount + " exceeds payment amount " + payment.getAmountCents()
            );
        }

        GatewayRefundResult refundResult = paymentGatewayAdapter.refund(new GatewayRefundRequest(
                payment.getOrderId(),
                payment.getId(),
                payment.getProviderTxId(),
                refundAmount,
                payment.getCurrency(),
                command.reason()
        ));
        if (!refundResult.succeeded()) {
            throw new InvalidPaymentStateException(
                    "GATEWAY_REFUND_FAILED",
                    refundResult.failureReason() != null ? refundResult.failureReason() : "Gateway refund failed"
            );
        }

        payment.markRefunded(command.reason());
        Payment saved = paymentWriteRepository.save(payment);
        txSupport.recordRefundLedger(saved, refundAmount, command.reason());
        txSupport.enqueueOutbox(
                saved.getOrderId(),
                PaymentTopicConstants.PAYMENT_REFUNDED,
                command.correlationId(),
                new PaymentRefundedEventPayload(saved.getOrderId(), saved.getId(), refundAmount)
        );
        log.info("Payment refunded orderId={} paymentId={} amountCents={}",
                saved.getOrderId(), saved.getId(), refundAmount);
        return saved;
    }
}
