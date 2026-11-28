package com.ecommerce.shipping.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

import java.util.UUID;

/**
 * Thrown when a shipment cannot be found for the requested identifier or order.
 */
public class ShipmentNotFoundException extends ResourceNotFoundException {

    public ShipmentNotFoundException(String message) {
        super("SHIPMENT_NOT_FOUND", message);
    }

    public static ShipmentNotFoundException forOrder(UUID orderId) {
        return new ShipmentNotFoundException("Shipment not found for order: " + orderId);
    }

    public static ShipmentNotFoundException forId(UUID shipmentId) {
        return new ShipmentNotFoundException("Shipment not found: " + shipmentId);
    }
}
