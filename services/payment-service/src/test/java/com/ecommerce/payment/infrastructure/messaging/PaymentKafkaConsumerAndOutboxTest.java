package com.ecommerce.payment.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.payment.application.command.AuthorizePaymentCommand;
import com.ecommerce.payment.application.command.AuthorizePaymentCommandHandler;
import com.ecommerce.payment.application.command.RefundPaymentCommand;
import com.ecommerce.payment.application.command.RefundPaymentCommandHandler;
import com.ecommerce.payment.domain.model.PaymentOutboxEvent;
import com.ecommerce.payment.domain.repository.PaymentOutboxRepository;
import com.ecommerce.payment.infrastructure.messaging.PaymentEventPayloads.PaymentAuthorizeCmdPayload;
import com.ecommerce.payment.infrastructure.messaging.PaymentEventPayloads.PaymentRefundCmdPayload;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentKafkaConsumerAndOutboxTest {

    @Mock
    private AuthorizePaymentCommandHandler authorizeHandler;
    @Mock
    private RefundPaymentCommandHandler refundHandler;
    @Mock
    private PaymentOutboxRepository outboxRepository;
    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private ObjectMapper objectMapper;
    private PaymentKafkaConsumer consumer;
    private PaymentOutboxPoller outboxPoller;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        consumer = new PaymentKafkaConsumer(objectMapper, authorizeHandler, refundHandler);
        outboxPoller = new PaymentOutboxPoller(outboxRepository, kafkaTemplate);
    }

    @Test
    void consumerParsesAuthorizeAndRefundCommandsFromOrderServiceEnvelope() throws Exception {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        BaseEvent<PaymentAuthorizeCmdPayload> authEvent = BaseEvent.of(
                PaymentTopicConstants.PAYMENT_AUTHORIZE_CMD,
                "order-service",
                "corr-auth-1",
                new PaymentAuthorizeCmdPayload(orderId, userId, 7500L, "USD")
        );
        consumer.onPaymentAuthorizeCommand(objectMapper.writeValueAsString(authEvent));

        ArgumentCaptor<AuthorizePaymentCommand> authCaptor = ArgumentCaptor.forClass(AuthorizePaymentCommand.class);
        verify(authorizeHandler).handle(authCaptor.capture());
        assertThat(authCaptor.getValue().eventId()).isEqualTo(authEvent.eventId());
        assertThat(authCaptor.getValue().orderId()).isEqualTo(orderId);
        assertThat(authCaptor.getValue().userId()).isEqualTo(userId);
        assertThat(authCaptor.getValue().amountCents()).isEqualTo(7500L);
        assertThat(authCaptor.getValue().currency()).isEqualTo("USD");
        assertThat(authCaptor.getValue().correlationId()).isEqualTo("corr-auth-1");

        BaseEvent<PaymentRefundCmdPayload> refundEvent = BaseEvent.of(
                PaymentTopicConstants.PAYMENT_REFUND_CMD,
                "order-service",
                "corr-ref-1",
                new PaymentRefundCmdPayload(orderId, userId, 7500L, "USD", "Cancelled by customer")
        );
        consumer.onPaymentRefundCommand(objectMapper.writeValueAsString(refundEvent));

        ArgumentCaptor<RefundPaymentCommand> refCaptor = ArgumentCaptor.forClass(RefundPaymentCommand.class);
        verify(refundHandler).handle(refCaptor.capture());
        assertThat(refCaptor.getValue().eventId()).isEqualTo(refundEvent.eventId());
        assertThat(refCaptor.getValue().orderId()).isEqualTo(orderId);
        assertThat(refCaptor.getValue().reason()).isEqualTo("Cancelled by customer");
    }

    @Test
    @SuppressWarnings("unchecked")
    void outboxPollerPublishesPendingEventsAndMarksSentOrFailed() {
        UUID orderId = UUID.randomUUID();
        PaymentOutboxEvent okEvent = new PaymentOutboxEvent(
                UUID.randomUUID(),
                "Payment",
                orderId.toString(),
                PaymentTopicConstants.PAYMENT_SUCCEEDED,
                "{\"eventType\":\"payment.succeeded\"}",
                "corr-out-1"
        );
        PaymentOutboxEvent failEvent = new PaymentOutboxEvent(
                UUID.randomUUID(),
                "Payment",
                orderId.toString(),
                PaymentTopicConstants.PAYMENT_FAILED,
                "{\"eventType\":\"payment.failed\"}",
                "corr-out-2"
        );

        when(outboxRepository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(okEvent, failEvent));
        CompletableFuture<SendResult<String, String>> successFuture = CompletableFuture.completedFuture(null);
        CompletableFuture<SendResult<String, String>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("Kafka unavailable"));

        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(successFuture)
                .thenReturn(failedFuture);

        outboxPoller.publishPendingEvents();

        assertThat(okEvent.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(failEvent.getStatus()).isEqualTo(OutboxStatus.FAILED);

        ArgumentCaptor<ProducerRecord<String, String>> recordCaptor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate, org.mockito.Mockito.times(2)).send(recordCaptor.capture());
        ProducerRecord<String, String> sentRecord = recordCaptor.getAllValues().get(0);
        assertThat(sentRecord.topic()).isEqualTo(PaymentTopicConstants.PAYMENT_SUCCEEDED);
        assertThat(sentRecord.key()).isEqualTo(orderId.toString());
        assertThat(new String(sentRecord.headers().lastHeader(CorrelationIdConstants.HEADER_NAME).value(), StandardCharsets.UTF_8))
                .isEqualTo("corr-out-1");
    }
}
