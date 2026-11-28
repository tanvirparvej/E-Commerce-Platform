package com.ecommerce.inventory.domain.exception;

import com.ecommerce.common.exception.BusinessRuleException;

/**
 * Thrown when an inventory command violates domain state invariants.
 */
public class InvalidInventoryStateException extends BusinessRuleException {

    public InvalidInventoryStateException(String errorCode, String message) {
        super(errorCode, message);
    }
}
