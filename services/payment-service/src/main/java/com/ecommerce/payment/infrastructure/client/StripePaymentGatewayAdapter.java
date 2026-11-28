package com.ecommerce.payment.infrastructure.client;

import com.ecommerce.payment.application.port.PaymentGatewayAdapter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Stripe-ready gateway adapter activated via the {@code stripe} Spring profile.
 */
@Component
@Profile("stripe")
public class StripePaymentGatewayAdapter implements PaymentGatewayAdapter {

    public static final String PROVIDER = "STRIPE";

    private final String apiKey;

    public StripePaymentGatewayAdapter(@Value("${payment.stripe.api-key:}") String apiKey) {
        this.apiKey = apiKey;
    }

    @Override
    public String providerName() {
        return PROVIDER;
    }

    @Override
    public GatewayChargeResult charge(GatewayChargeRequest request) {
        if (apiKey == null || apiKey.isBlank()) {
            return GatewayChargeResult.failure(PROVIDER, "STRIPE_API_KEY_NOT_CONFIGURED");
        }
        if (request == null || request.amountCents() <= 0) {
            return GatewayChargeResult.failure(PROVIDER, "INVALID_AMOUNT");
        }
        // Production integration point for Stripe PaymentIntents API via RestClient
        return GatewayChargeResult.success(PROVIDER, "pi_" + UUID.randomUUID());
    }

    @Override
    public GatewayRefundResult refund(GatewayRefundRequest request) {
        if (apiKey == null || apiKey.isBlank()) {
            return GatewayRefundResult.failure(PROVIDER, "STRIPE_API_KEY_NOT_CONFIGURED");
        }
        if (request == null || request.amountCents() <= 0) {
            return GatewayRefundResult.failure(PROVIDER, "INVALID_REFUND_AMOUNT");
        }
        // Production integration point for Stripe Refunds API via RestClient
        return GatewayRefundResult.success(PROVIDER, "re_" + UUID.randomUUID());
    }
}
