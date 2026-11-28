package com.ecommerce.payment.application.port;

import java.util.UUID;

/**
 * Port abstracting external payment gateway authorization and refund execution.
 */
public interface PaymentGatewayAdapter {

    String providerName();

    GatewayChargeResult charge(GatewayChargeRequest request);

    GatewayRefundResult refund(GatewayRefundRequest request);

    record GatewayChargeRequest(
            UUID orderId,
            UUID userId,
            long amountCents,
            String currency,
            String idempotencyKey
    ) {
    }

    record GatewayChargeResult(
            boolean succeeded,
            String provider,
            String providerTxId,
            String failureReason
    ) {
        public static GatewayChargeResult success(String provider, String providerTxId) {
            return new GatewayChargeResult(true, provider, providerTxId, null);
        }

        public static GatewayChargeResult failure(String provider, String failureReason) {
            return new GatewayChargeResult(false, provider, null, failureReason);
        }
    }

    record GatewayRefundRequest(
            UUID orderId,
            UUID paymentId,
            String providerTxId,
            long amountCents,
            String currency,
            String reason
    ) {
    }

    record GatewayRefundResult(
            boolean succeeded,
            String provider,
            String providerRefundTxId,
            String failureReason
    ) {
        public static GatewayRefundResult success(String provider, String providerRefundTxId) {
            return new GatewayRefundResult(true, provider, providerRefundTxId, null);
        }

        public static GatewayRefundResult failure(String provider, String failureReason) {
            return new GatewayRefundResult(false, provider, null, failureReason);
        }
    }
}
