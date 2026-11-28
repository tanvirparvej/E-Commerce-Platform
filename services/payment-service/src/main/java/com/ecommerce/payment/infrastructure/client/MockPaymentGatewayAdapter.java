package com.ecommerce.payment.infrastructure.client;

import com.ecommerce.payment.application.port.PaymentGatewayAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Deterministic mock payment gateway active on the default (non-stripe) profile.
 * Succeeds for valid amounts unless {@code amountCents % 100 == 99}, which declines with {@code MOCK_CARD_DECLINED}.
 */
@Component
@Profile("!stripe")
public class MockPaymentGatewayAdapter implements PaymentGatewayAdapter {

    public static final String PROVIDER = "MOCK";
    public static final String DECLINE_REASON = "MOCK_CARD_DECLINED";

    @Override
    public String providerName() {
        return PROVIDER;
    }

    @Override
    public GatewayChargeResult charge(GatewayChargeRequest request) {
        if (request == null || request.amountCents() <= 0) {
            return GatewayChargeResult.failure(PROVIDER, "INVALID_AMOUNT");
        }
        if (request.amountCents() % 100 == 99) {
            return GatewayChargeResult.failure(PROVIDER, DECLINE_REASON);
        }
        String txId = "mock_tx_" + UUID.randomUUID();
        return GatewayChargeResult.success(PROVIDER, txId);
    }

    @Override
    public GatewayRefundResult refund(GatewayRefundRequest request) {
        if (request == null || request.amountCents() <= 0) {
            return GatewayRefundResult.failure(PROVIDER, "INVALID_REFUND_AMOUNT");
        }
        String refundTxId = "mock_re_" + UUID.randomUUID();
        return GatewayRefundResult.success(PROVIDER, refundTxId);
    }
}
