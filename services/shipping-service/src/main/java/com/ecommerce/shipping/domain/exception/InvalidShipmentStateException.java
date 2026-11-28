package com.ecommerce.shipping.domain.exception;

import com.ecommerce.common.exception.BusinessRuleException;

/**
 * Thrown when a shipment lifecycle transition or command violates domain invariants.
 */
public class InvalidShipmentStateException extends BusinessRuleException {

    public InvalidShipmentStateException(String errorCode, String message) {
        super(errorCode, message);
    }

    public InvalidShipmentStateException(String message) {
        super("INVALID_SHIPMENT_STATE", message);
    }
}
