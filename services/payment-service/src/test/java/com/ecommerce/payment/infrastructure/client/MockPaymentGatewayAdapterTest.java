package com.ecommerce.payment.infrastructure.client;

import com.ecommerce.payment.application.port.PaymentGatewayAdapter.GatewayChargeRequest;
import com.ecommerce.payment.application.port.PaymentGatewayAdapter.GatewayChargeResult;
import com.ecommerce.payment.application.port.PaymentGatewayAdapter.GatewayRefundRequest;
import com.ecommerce.payment.application.port.PaymentGatewayAdapter.GatewayRefundResult;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MockPaymentGatewayAdapterTest {

    private final MockPaymentGatewayAdapter adapter = new MockPaymentGatewayAdapter();

    @Test
    void chargeSucceedsWhenAmountDoesNotEndIn99() {
        GatewayChargeResult result = adapter.charge(
                new GatewayChargeRequest(UUID.randomUUID(), UUID.randomUUID(), 2500L, "USD", "key-1")
        );

        assertThat(result.succeeded()).isTrue();
        assertThat(result.provider()).isEqualTo("MOCK");
        assertThat(result.providerTxId()).startsWith("mock_tx_");
        assertThat(result.failureReason()).isNull();
    }

    @Test
    void chargeDeclinesDeterministicallyWhenAmountMod100Equals99() {
        for (long decliningAmount : new long[]{99L, 199L, 1999L}) {
            GatewayChargeResult result = adapter.charge(
                    new GatewayChargeRequest(UUID.randomUUID(), UUID.randomUUID(), decliningAmount, "USD", "key-" + decliningAmount)
            );

            assertThat(result.succeeded()).isFalse();
            assertThat(result.provider()).isEqualTo("MOCK");
            assertThat(result.providerTxId()).isNull();
            assertThat(result.failureReason()).isEqualTo(MockPaymentGatewayAdapter.DECLINE_REASON);
        }
    }

    @Test
    void chargeDeclinesNonPositiveAmounts() {
        GatewayChargeResult result = adapter.charge(
                new GatewayChargeRequest(UUID.randomUUID(), UUID.randomUUID(), 0L, "USD", "key-zero")
        );

        assertThat(result.succeeded()).isFalse();
        assertThat(result.failureReason()).isEqualTo("INVALID_AMOUNT");
    }

    @Test
    void refundSucceedsForPositiveAmount() {
        GatewayRefundResult result = adapter.refund(
                new GatewayRefundRequest(UUID.randomUUID(), UUID.randomUUID(), "mock_tx_123", 2500L, "USD", "Customer cancelled")
        );

        assertThat(result.succeeded()).isTrue();
        assertThat(result.provider()).isEqualTo("MOCK");
        assertThat(result.providerRefundTxId()).startsWith("mock_re_");
    }
}
