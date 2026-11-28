package com.ecommerce.payment.application.query;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.payment.api.dto.PaymentLedgerEntryResponse;
import com.ecommerce.payment.api.dto.PaymentResponse;
import com.ecommerce.payment.domain.exception.PaymentNotFoundException;
import com.ecommerce.payment.domain.model.Payment;
import com.ecommerce.payment.domain.repository.PaymentLedgerRepository;
import com.ecommerce.payment.domain.repository.PaymentReadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * CQRS read-side handler fetching payment state and double-entry ledger lines with ownership checks.
 */
@Service
public class GetPaymentByOrderQueryHandler {

    private final PaymentReadRepository paymentReadRepository;
    private final PaymentLedgerRepository paymentLedgerRepository;

    public GetPaymentByOrderQueryHandler(
            PaymentReadRepository paymentReadRepository,
            PaymentLedgerRepository paymentLedgerRepository
    ) {
        this.paymentReadRepository = paymentReadRepository;
        this.paymentLedgerRepository = paymentLedgerRepository;
    }

    @Transactional(readOnly = true)
    public PaymentResponse handle(GetPaymentByOrderQuery query) {
        Payment payment = paymentReadRepository.findByOrderId(query.orderId())
                .orElseThrow(() -> new PaymentNotFoundException(query.orderId()));

        boolean isAdmin = query.requester().hasRole("ROLE_ADMIN");
        if (!isAdmin && !payment.getUserId().equals(query.requester().userId())) {
            throw new ForbiddenException("PAYMENT_ACCESS_DENIED", "You do not have permission to view this payment");
        }

        List<PaymentLedgerEntryResponse> ledgerEntries = paymentLedgerRepository
                .findByPaymentIdOrderByCreatedAtAsc(payment.getId())
                .stream()
                .map(entry -> new PaymentLedgerEntryResponse(
                        entry.getId(),
                        entry.getEntryType(),
                        entry.getAccount(),
                        entry.getAmountCents(),
                        entry.getCurrency(),
                        entry.getDescription(),
                        entry.getCreatedAt()
                ))
                .toList();

        return new PaymentResponse(
                payment.getId(),
                payment.getOrderId(),
                payment.getUserId(),
                payment.getAmountCents(),
                payment.getCurrency(),
                payment.getProvider(),
                payment.getProviderTxId(),
                payment.getStatus().name(),
                payment.getFailureReason(),
                payment.getCreatedAt(),
                payment.getUpdatedAt(),
                ledgerEntries
        );
    }
}
