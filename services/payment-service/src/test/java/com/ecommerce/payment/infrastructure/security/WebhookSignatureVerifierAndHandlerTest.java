package com.ecommerce.payment.infrastructure.security;

import com.ecommerce.common.exception.UnauthorizedException;
import com.ecommerce.payment.api.dto.WebhookAckResponse;
import com.ecommerce.payment.application.command.PaymentTransactionalSupport;
import com.ecommerce.payment.application.command.ProcessWebhookCommand;
import com.ecommerce.payment.application.command.ProcessWebhookCommandHandler;
import com.ecommerce.payment.domain.model.Payment;
import com.ecommerce.payment.domain.model.PaymentStatus;
import com.ecommerce.payment.domain.repository.PaymentLedgerRepository;
import com.ecommerce.payment.domain.repository.PaymentOutboxRepository;
import com.ecommerce.payment.domain.repository.PaymentWriteRepository;
import com.ecommerce.payment.domain.repository.ProcessedEventRepository;
import com.ecommerce.payment.infrastructure.config.PaymentWebhookProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebhookSignatureVerifierAndHandlerTest {

    @Mock
    private PaymentWriteRepository paymentWriteRepository;
    @Mock
    private PaymentLedgerRepository paymentLedgerRepository;
    @Mock
    private PaymentOutboxRepository paymentOutboxRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;

    private WebhookSignatureVerifier verifier;
    private ProcessWebhookCommandHandler webhookHandler;

    @BeforeEach
    void setUp() {
        PaymentWebhookProperties props = new PaymentWebhookProperties();
        props.setSecret("default-secret");
        props.setProviderSecrets(Map.of("stripe", "stripe-secret-123"));
        verifier = new WebhookSignatureVerifier(props);

        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        PaymentTransactionalSupport txSupport = new PaymentTransactionalSupport(
                processedEventRepository,
                paymentLedgerRepository,
                paymentOutboxRepository,
                objectMapper
        );
        webhookHandler = new ProcessWebhookCommandHandler(verifier, objectMapper, paymentWriteRepository, txSupport);
    }

    @Test
    void verifiesValidHexAndPrefixedHmacSignaturesAndRejectsInvalidOnes() {
        String payload = "{\"eventId\":\"11111111-1111-1111-1111-111111111111\",\"eventType\":\"charge.succeeded\"}";
        String stripeHex = WebhookSignatureVerifier.computeHmacSha256Hex("stripe-secret-123", payload);

        assertThatCode(() -> verifier.verifyOrThrow("stripe", payload, stripeHex)).doesNotThrowAnyException();
        assertThatCode(() -> verifier.verifyOrThrow("stripe", payload, "sha256=" + stripeHex)).doesNotThrowAnyException();

        String fallbackHex = WebhookSignatureVerifier.computeHmacSha256Hex("default-secret", payload);
        assertThatCode(() -> verifier.verifyOrThrow("adyen", payload, fallbackHex)).doesNotThrowAnyException();

        assertThatThrownBy(() -> verifier.verifyOrThrow("stripe", payload, null))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> verifier.verifyOrThrow("stripe", payload, "deadbeef"))
                .isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> verifier.verifyOrThrow("stripe", payload + " ", stripeHex))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void webhookHandlerReconcilesPendingPaymentAndIgnoresDuplicates() {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Payment pending = new Payment(orderId, userId, 4200L, "USD", "STRIPE", "authorize:" + orderId);

        String payload = """
                {
                  "eventId": "%s",
                  "eventType": "payment_intent.succeeded",
                  "orderId": "%s",
                  "providerTxId": "pi_abc123",
                  "status": "SUCCEEDED"
                }
                """.formatted(eventId, orderId);
        String sig = "sha256=" + WebhookSignatureVerifier.computeHmacSha256Hex("stripe-secret-123", payload);

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(paymentWriteRepository.findByOrderId(orderId)).thenReturn(Optional.of(pending));
        when(paymentWriteRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        WebhookAckResponse ack = webhookHandler.handle(new ProcessWebhookCommand("stripe", sig, payload, "corr-wh"));
        assertThat(ack.status()).isEqualTo("PROCESSED");
        assertThat(pending.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        verify(paymentLedgerRepository).saveAll(any());
        verify(paymentOutboxRepository).save(any());

        when(processedEventRepository.existsById(eventId)).thenReturn(true);
        WebhookAckResponse dupAck = webhookHandler.handle(new ProcessWebhookCommand("stripe", sig, payload, "corr-wh"));
        assertThat(dupAck.status()).isEqualTo("DUPLICATE_IGNORED");
        verify(paymentWriteRepository, never()).findById(any());
    }
}
