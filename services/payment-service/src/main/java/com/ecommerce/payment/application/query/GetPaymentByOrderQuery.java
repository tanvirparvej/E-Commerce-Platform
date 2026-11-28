package com.ecommerce.payment.application.query;

import com.ecommerce.common.security.SecurityUser;

import java.util.UUID;

/**
 * CQRS query to retrieve payment details and ledger entries for an order.
 */
public record GetPaymentByOrderQuery(
        UUID orderId,
        SecurityUser requester
) {
}
