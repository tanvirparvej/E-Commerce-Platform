package com.ecommerce.inventory.domain.exception;

import com.ecommerce.common.exception.BusinessRuleException;

/**
 * Thrown when available or reserved stock cannot satisfy the requested mutation.
 */
public class InsufficientStockException extends BusinessRuleException {

    public InsufficientStockException(String message) {
        super("INSUFFICIENT_STOCK", message);
    }
}
