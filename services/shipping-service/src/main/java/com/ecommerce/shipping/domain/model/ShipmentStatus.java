package com.ecommerce.shipping.domain.model;

/**
 * Lifecycle states for a shipment: LABEL_CREATED -> IN_TRANSIT -> OUT_FOR_DELIVERY -> DELIVERED.
 */
public enum ShipmentStatus {
    LABEL_CREATED,
    IN_TRANSIT,
    OUT_FOR_DELIVERY,
    DELIVERED;

    public boolean canTransitionTo(ShipmentStatus target) {
        if (target == null) {
            return false;
        }
        return switch (this) {
            case LABEL_CREATED -> target == IN_TRANSIT;
            case IN_TRANSIT -> target == OUT_FOR_DELIVERY;
            case OUT_FOR_DELIVERY -> target == DELIVERED;
            case DELIVERED -> false;
        };
    }
}
