package com.ecommerce.shipping.infrastructure.messaging;

/**
 * Kafka topic names consumed and produced by shipping-service.
 */
public final class ShippingTopicConstants {

    public static final String PRODUCER = "shipping-service";
    public static final String SHIPPING_CREATE_CMD = "shipping.create.cmd";
    public static final String SHIPPING_CREATED = "shipping.created";
    public static final String SHIPPING_DISPATCHED = "shipping.dispatched";
    public static final String SHIPPING_DELIVERED = "shipping.delivered";

    private ShippingTopicConstants() {
    }
}
