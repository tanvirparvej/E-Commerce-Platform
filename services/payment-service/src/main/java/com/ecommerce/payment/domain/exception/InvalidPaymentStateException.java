package com.ecommerce.payment.domain.exception;

import com.ecommerce.common.exception.BusinessRuleException;

/**
 * Raised when a payment state transition or ledger invariant is violated.
 */
public class InvalidPaymentStateException extends BusinessRuleException {

    public InvalidPaymentStateException(String errorCode, String message) {
        super(errorCode, message);
    }
}
