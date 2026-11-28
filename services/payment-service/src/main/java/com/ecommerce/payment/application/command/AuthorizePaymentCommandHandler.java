package com.ecommerce.payment.application.command;

import com.ecommerce.payment.application.port.PaymentGatewayAdapter;
import com.ecommerce.payment.application.port.PaymentGatewayAdapter.GatewayChargeRequest;
import com.ecommerce.payment.application.port.PaymentGatewayAdapter.GatewayChargeResult;
import com.ecommerce.payment.domain.model.Payment;
import com.ecommerce.payment.domain.repository.PaymentWriteRepository;
import com.ecommerce.payment.infrastructure.messaging.PaymentEventPayloads.PaymentFailedEventPayload;
import com.ecommerce.payment.infrastructure.messaging.PaymentEventPayloads.PaymentSucceededEventPayload;
import com.ecommerce.payment.infrastructure.messaging.PaymentTopicConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Handles idempotent payment authorization, double-entry ledger recording, and outbox event emission.
 */
@Service
public class AuthorizePaymentCommandHandler {

    private static final Logger log = LoggerFactory.getLogger(AuthorizePaymentCommandHandler.class);

    private final PaymentWriteRepository paymentWriteRepository;
    private final PaymentGatewayAdapter paymentGatewayAdapter;
    private final PaymentTransactionalSupport txSupport;

    public AuthorizePaymentCommandHandler(
            PaymentWriteRepository paymentWriteRepository,
            PaymentGatewayAdapter paymentGatewayAdapter,
            PaymentTransactionalSupport txSupport
    ) {
        this.paymentWriteRepository = paymentWriteRepository;
        this.paymentGatewayAdapter = paymentGatewayAdapter;
        this.txSupport = txSupport;
    }

    @Transactional
    public Optional<Payment> handle(AuthorizePaymentCommand command) {
        if (!txSupport.claimEvent(command.eventId(), PaymentTopicConstants.PAYMENT_AUTHORIZE_CMD)) {
            log.debug("Skipping duplicate payment.authorize.cmd eventId={}", command.eventId());
            return paymentWriteRepository.findByOrderId(command.orderId());
        }

        Optional<Payment> existing = paymentWriteRepository.findByOrderId(command.orderId());
        if (existing.isPresent()) {
            log.info("Idempotent hit: payment already exists for orderId={} status={}",
                    command.orderId(), existing.get().getStatus());
            return existing;
        }

        String idempotencyKey = "authorize:" + command.orderId();
        Payment payment = new Payment(
                command.orderId(),
                command.userId(),
                command.amountCents(),
                command.currency(),
                paymentGatewayAdapter.providerName(),
                idempotencyKey
        );

        GatewayChargeResult result = paymentGatewayAdapter.charge(new GatewayChargeRequest(
                command.orderId(),
                command.userId(),
                command.amountCents(),
                payment.getCurrency(),
                idempotencyKey
        ));

        if (result.succeeded()) {
            payment.markSucceeded(result.provider(), result.providerTxId());
            Payment saved = paymentWriteRepository.save(payment);
            txSupport.recordAuthorizationLedger(saved);
            txSupport.enqueueOutbox(
                    saved.getOrderId(),
                    PaymentTopicConstants.PAYMENT_SUCCEEDED,
                    command.correlationId(),
                    new PaymentSucceededEventPayload(saved.getOrderId(), saved.getId())
            );
            log.info("Payment authorized orderId={} paymentId={} providerTxId={}",
                    saved.getOrderId(), saved.getId(), saved.getProviderTxId());
            return Optional.of(saved);
        }

        payment.markFailed(result.provider(), result.failureReason());
        Payment saved = paymentWriteRepository.save(payment);
        txSupport.enqueueOutbox(
                saved.getOrderId(),
                PaymentTopicConstants.PAYMENT_FAILED,
                command.correlationId(),
                new PaymentFailedEventPayload(saved.getOrderId(), saved.getFailureReason())
        );
        log.info("Payment declined orderId={} paymentId={} reason={}",
                saved.getOrderId(), saved.getId(), saved.getFailureReason());
        return Optional.of(saved);
    }
}
