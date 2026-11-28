package com.ecommerce.payment.application.query;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.security.SecurityUser;
import com.ecommerce.payment.api.dto.PaymentResponse;
import com.ecommerce.payment.domain.exception.PaymentNotFoundException;
import com.ecommerce.payment.domain.model.LedgerEntryType;
import com.ecommerce.payment.domain.model.Payment;
import com.ecommerce.payment.domain.model.PaymentLedgerEntry;
import com.ecommerce.payment.domain.repository.PaymentLedgerRepository;
import com.ecommerce.payment.domain.repository.PaymentReadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetPaymentByOrderQueryHandlerTest {

    @Mock
    private PaymentReadRepository paymentReadRepository;
    @Mock
    private PaymentLedgerRepository paymentLedgerRepository;

    private GetPaymentByOrderQueryHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GetPaymentByOrderQueryHandler(paymentReadRepository, paymentLedgerRepository);
    }

    @Test
    void returnsPaymentAndLedgerForOwnerAndAdminAndDeniesOtherCustomers() {
        UUID orderId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();

        Payment payment = new Payment(orderId, ownerId, 2500L, "USD", "MOCK", "authorize:" + orderId);
        payment.markSucceeded("MOCK", "mock_tx_1");
        List<PaymentLedgerEntry> ledger = List.of(
                new PaymentLedgerEntry(payment.getId(), LedgerEntryType.DEBIT, "CUSTOMER_CLEARING", 2500L, "USD", "Charge"),
                new PaymentLedgerEntry(payment.getId(), LedgerEntryType.CREDIT, "MERCHANT_SETTLEMENT", 2500L, "USD", "Credit")
        );

        when(paymentReadRepository.findByOrderId(orderId)).thenReturn(Optional.of(payment));
        when(paymentLedgerRepository.findByPaymentIdOrderByCreatedAtAsc(payment.getId())).thenReturn(ledger);

        PaymentResponse ownerView = handler.handle(new GetPaymentByOrderQuery(
                orderId, new SecurityUser(ownerId, "owner@example.com", Set.of("ROLE_CUSTOMER"))
        ));
        assertThat(ownerView.orderId()).isEqualTo(orderId);
        assertThat(ownerView.ledgerEntries()).hasSize(2);

        PaymentResponse adminView = handler.handle(new GetPaymentByOrderQuery(
                orderId, new SecurityUser(otherId, "admin@example.com", Set.of("ROLE_ADMIN"))
        ));
        assertThat(adminView.id()).isEqualTo(payment.getId());

        assertThatThrownBy(() -> handler.handle(new GetPaymentByOrderQuery(
                orderId, new SecurityUser(otherId, "other@example.com", Set.of("ROLE_CUSTOMER"))
        )))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void throwsPaymentNotFoundWhenMissing() {
        UUID orderId = UUID.randomUUID();
        when(paymentReadRepository.findByOrderId(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new GetPaymentByOrderQuery(
                orderId, new SecurityUser(UUID.randomUUID(), "user@example.com", Set.of("ROLE_CUSTOMER"))
        )))
                .isInstanceOf(PaymentNotFoundException.class);
    }
}
