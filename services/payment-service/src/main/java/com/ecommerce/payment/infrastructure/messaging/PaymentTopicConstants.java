package com.ecommerce.payment.infrastructure.messaging;

/**
 * Kafka topic and eventType constants shared between payment-service and order-service Saga orchestrator.
 */
public final class PaymentTopicConstants {

    public static final String PRODUCER = "payment-service";

    // Consumed command topics
    public static final String PAYMENT_AUTHORIZE_CMD = "payment.authorize.cmd";
    public static final String PAYMENT_REFUND_CMD = "payment.refund.cmd";

    // Produced domain event topics
    public static final String PAYMENT_SUCCEEDED = "payment.succeeded";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String PAYMENT_REFUNDED = "payment.refunded";

    private PaymentTopicConstants() {
    }
}
