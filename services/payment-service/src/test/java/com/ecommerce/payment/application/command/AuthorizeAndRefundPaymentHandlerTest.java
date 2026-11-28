package com.ecommerce.payment.application.command;

import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.payment.application.port.PaymentGatewayAdapter;
import com.ecommerce.payment.domain.exception.InvalidPaymentStateException;
import com.ecommerce.payment.domain.model.LedgerEntryType;
import com.ecommerce.payment.domain.model.Payment;
import com.ecommerce.payment.domain.model.PaymentLedgerEntry;
import com.ecommerce.payment.domain.model.PaymentOutboxEvent;
import com.ecommerce.payment.domain.model.PaymentStatus;
import com.ecommerce.payment.domain.model.ProcessedEvent;
import com.ecommerce.payment.domain.repository.PaymentLedgerRepository;
import com.ecommerce.payment.domain.repository.PaymentOutboxRepository;
import com.ecommerce.payment.domain.repository.PaymentWriteRepository;
import com.ecommerce.payment.domain.repository.ProcessedEventRepository;
import com.ecommerce.payment.infrastructure.client.MockPaymentGatewayAdapter;
import com.ecommerce.payment.infrastructure.messaging.PaymentTopicConstants;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthorizeAndRefundPaymentHandlerTest {

    @Mock
    private PaymentWriteRepository paymentWriteRepository;
    @Mock
    private PaymentLedgerRepository paymentLedgerRepository;
    @Mock
    private PaymentOutboxRepository paymentOutboxRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;

    private PaymentGatewayAdapter gatewayAdapter;
    private ObjectMapper objectMapper;
    private AuthorizePaymentCommandHandler authorizeHandler;
    private RefundPaymentCommandHandler refundHandler;

    @BeforeEach
    void setUp() {
        gatewayAdapter = spy(new MockPaymentGatewayAdapter());
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        PaymentTransactionalSupport txSupport = new PaymentTransactionalSupport(
                processedEventRepository,
                paymentLedgerRepository,
                paymentOutboxRepository,
                objectMapper
        );
        authorizeHandler = new AuthorizePaymentCommandHandler(paymentWriteRepository, gatewayAdapter, txSupport);
        refundHandler = new RefundPaymentCommandHandler(paymentWriteRepository, gatewayAdapter, txSupport);
    }

    @Test
    void authorizeSucceedsPostsBalancedDoubleEntryLedgerAndOutboxEvent() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(paymentWriteRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(paymentWriteRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        Optional<Payment> result = authorizeHandler.handle(
                new AuthorizePaymentCommand(eventId, orderId, userId, 4500L, "USD", "corr-123")
        );

        assertThat(result).isPresent();
        Payment payment = result.get();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.getVersion()).isNull();
        assertThat(payment.getProviderTxId()).startsWith("mock_tx_");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PaymentLedgerEntry>> ledgerCaptor = ArgumentCaptor.forClass(List.class);
        verify(paymentLedgerRepository).saveAll(ledgerCaptor.capture());
        List<PaymentLedgerEntry> entries = ledgerCaptor.getValue();
        assertThat(entries).hasSize(2);
        long debits = entries.stream()
                .filter(e -> e.getEntryType() == LedgerEntryType.DEBIT)
                .mapToLong(PaymentLedgerEntry::getAmountCents).sum();
        long credits = entries.stream()
                .filter(e -> e.getEntryType() == LedgerEntryType.CREDIT)
                .mapToLong(PaymentLedgerEntry::getAmountCents).sum();
        assertThat(debits).isEqualTo(4500L);
        assertThat(credits).isEqualTo(4500L);

        ArgumentCaptor<PaymentOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(PaymentOutboxEvent.class);
        verify(paymentOutboxRepository).save(outboxCaptor.capture());
        PaymentOutboxEvent outbox = outboxCaptor.getValue();
        assertThat(outbox.getEventType()).isEqualTo(PaymentTopicConstants.PAYMENT_SUCCEEDED);
        BaseEvent<Map<String, Object>> envelope = objectMapper.readValue(outbox.getPayload(), new TypeReference<>() {});
        assertThat(envelope.payload().get("orderId")).isEqualTo(orderId.toString());
        assertThat(envelope.payload().get("paymentId")).isEqualTo(payment.getId().toString());
    }

    @Test
    void authorizeDeclinesOnAmountEndingIn99AndEmitsPaymentFailedWithoutLedger() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(paymentWriteRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(paymentWriteRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        Optional<Payment> result = authorizeHandler.handle(
                new AuthorizePaymentCommand(eventId, orderId, userId, 1999L, "USD", "corr-decline")
        );

        assertThat(result).isPresent();
        assertThat(result.get().getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(result.get().getFailureReason()).isEqualTo("MOCK_CARD_DECLINED");

        verify(paymentLedgerRepository, never()).saveAll(any());

        ArgumentCaptor<PaymentOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(PaymentOutboxEvent.class);
        verify(paymentOutboxRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo(PaymentTopicConstants.PAYMENT_FAILED);
        BaseEvent<Map<String, Object>> envelope = objectMapper.readValue(outboxCaptor.getValue().getPayload(), new TypeReference<>() {});
        assertThat(envelope.payload().get("orderId")).isEqualTo(orderId.toString());
        assertThat(envelope.payload().get("reason")).isEqualTo("MOCK_CARD_DECLINED");
    }

    @Test
    void duplicateAuthorizeByProcessedEventOrExistingOrderIsIdempotent() {
        UUID duplicateEventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Payment existingPayment = new Payment(orderId, userId, 3000L, "USD", "MOCK", "authorize:" + orderId);
        existingPayment.markSucceeded("MOCK", "mock_tx_existing");

        when(processedEventRepository.existsById(duplicateEventId)).thenReturn(true);
        when(paymentWriteRepository.findByOrderId(orderId)).thenReturn(Optional.of(existingPayment));

        Optional<Payment> firstRetry = authorizeHandler.handle(
                new AuthorizePaymentCommand(duplicateEventId, orderId, userId, 3000L, "USD", "corr-dup")
        );
        assertThat(firstRetry).contains(existingPayment);
        verify(gatewayAdapter, never()).charge(any());
        verify(paymentLedgerRepository, never()).saveAll(any());
        verify(paymentOutboxRepository, never()).save(any());

        UUID newEventIdSameOrder = UUID.randomUUID();
        when(processedEventRepository.existsById(newEventIdSameOrder)).thenReturn(false);

        Optional<Payment> secondRetry = authorizeHandler.handle(
                new AuthorizePaymentCommand(newEventIdSameOrder, orderId, userId, 3000L, "USD", "corr-dup2")
        );
        assertThat(secondRetry).contains(existingPayment);
        verify(processedEventRepository).save(any(ProcessedEvent.class));
        verify(gatewayAdapter, never()).charge(any());
        verify(paymentLedgerRepository, never()).saveAll(any());
        verify(paymentOutboxRepository, never()).save(any());
    }

    @Test
    void refundSucceedsPostsRefundLedgerAndOutboxAndIsIdempotentOnDuplicate() throws Exception {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Payment payment = new Payment(orderId, userId, 5000L, "USD", "MOCK", "authorize:" + orderId);
        payment.markSucceeded("MOCK", "mock_tx_1");

        UUID refundEventId = UUID.randomUUID();
        when(processedEventRepository.existsById(refundEventId)).thenReturn(false);
        when(paymentWriteRepository.findByOrderId(orderId)).thenReturn(Optional.of(payment));
        when(paymentWriteRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        Payment refunded = refundHandler.handle(
                new RefundPaymentCommand(refundEventId, orderId, userId, 5000L, "USD", "Order cancelled", "corr-ref")
        );
        assertThat(refunded.getStatus()).isEqualTo(PaymentStatus.REFUNDED);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PaymentLedgerEntry>> ledgerCaptor = ArgumentCaptor.forClass(List.class);
        verify(paymentLedgerRepository).saveAll(ledgerCaptor.capture());
        List<PaymentLedgerEntry> entries = ledgerCaptor.getValue();
        assertThat(entries).extracting(PaymentLedgerEntry::getEntryType)
                .containsExactly(LedgerEntryType.REFUND, LedgerEntryType.CREDIT);
        assertThat(entries).extracting(PaymentLedgerEntry::getAmountCents)
                .containsExactly(5000L, 5000L);

        ArgumentCaptor<PaymentOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(PaymentOutboxEvent.class);
        verify(paymentOutboxRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo(PaymentTopicConstants.PAYMENT_REFUNDED);
        BaseEvent<Map<String, Object>> envelope = objectMapper.readValue(outboxCaptor.getValue().getPayload(), new TypeReference<>() {});
        assertThat(envelope.payload().get("orderId")).isEqualTo(orderId.toString());
        assertThat(envelope.payload().get("paymentId")).isEqualTo(payment.getId().toString());
        assertThat(((Number) envelope.payload().get("amountCents")).longValue()).isEqualTo(5000L);

        // Second refund command with a new eventId for already REFUNDED payment is a no-op
        UUID duplicateRefundEventId = UUID.randomUUID();
        when(processedEventRepository.existsById(duplicateRefundEventId)).thenReturn(false);
        Payment secondCall = refundHandler.handle(
                new RefundPaymentCommand(duplicateRefundEventId, orderId, userId, 5000L, "USD", "Retry", "corr-ref-2")
        );
        assertThat(secondCall.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        verify(gatewayAdapter).refund(any());
    }

    @Test
    void refundThrowsWhenPaymentIsFailed() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Payment failedPayment = new Payment(orderId, userId, 1999L, "USD", "MOCK", "authorize:" + orderId);
        failedPayment.markFailed("MOCK", "MOCK_CARD_DECLINED");

        UUID eventId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(paymentWriteRepository.findByOrderId(orderId)).thenReturn(Optional.of(failedPayment));

        assertThatThrownBy(() -> refundHandler.handle(
                new RefundPaymentCommand(eventId, orderId, userId, 1999L, "USD", "Cancel", "corr-err")
        ))
                .isInstanceOf(InvalidPaymentStateException.class);
    }
}
