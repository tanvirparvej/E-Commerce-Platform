package com.ecommerce.shipping.application.query;

import java.util.UUID;

/**
 * CQRS query for fetching shipment tracking details by order ID with ownership authorization.
 */
public record GetShipmentByOrderQuery(
        UUID orderId,
        UUID requesterId,
        boolean admin
) {
}
