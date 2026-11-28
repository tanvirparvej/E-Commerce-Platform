package com.ecommerce.payment.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

import java.util.UUID;

/**
 * Raised when a payment record cannot be found for a given order or payment ID.
 */
public class PaymentNotFoundException extends ResourceNotFoundException {

    public PaymentNotFoundException(UUID orderId) {
        super("PAYMENT_NOT_FOUND", "Payment not found for order: " + orderId);
    }

    public PaymentNotFoundException(String message) {
        super("PAYMENT_NOT_FOUND", message);
    }
}
