package com.ecommerce.shipping.domain.model;

import com.ecommerce.shipping.domain.exception.InvalidShipmentStateException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShipmentTest {

    @Test
    void createInitializesLabelCreatedWithNullVersionAndInitialEvent() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Shipment shipment = Shipment.create(
                orderId,
                userId,
                "FASTSHIP",
                "TRK-1234567890AB",
                "{\"city\":\"Seattle\"}",
                "Fulfillment Center",
                "Label generated"
        );

        assertThat(shipment.getId()).isNotNull();
        assertThat(shipment.getVersion()).isNull();
        assertThat(shipment.getOrderId()).isEqualTo(orderId);
        assertThat(shipment.getUserId()).isEqualTo(userId);
        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.LABEL_CREATED);
        assertThat(shipment.getShippedAt()).isNull();
        assertThat(shipment.getDeliveredAt()).isNull();
        assertThat(shipment.getEvents()).hasSize(1);
        assertThat(shipment.getEvents().getFirst().getStatus()).isEqualTo(ShipmentStatus.LABEL_CREATED);
    }

    @Test
    void validLifecycleTransitionsAdvanceThroughAllStatusesAndSetTimestamps() {
        Shipment shipment = Shipment.create(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "FASTSHIP",
                "TRK-ABC123",
                "{\"city\":\"Austin\"}",
                null,
                null
        );

        shipment.transitionTo(ShipmentStatus.IN_TRANSIT, "Austin Hub", "Departed origin hub");
        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.IN_TRANSIT);
        assertThat(shipment.getShippedAt()).isNotNull();
        assertThat(shipment.getDeliveredAt()).isNull();

        shipment.transitionTo(ShipmentStatus.OUT_FOR_DELIVERY, "Local Depot", "Out with courier");
        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.OUT_FOR_DELIVERY);
        assertThat(shipment.getDeliveredAt()).isNull();

        shipment.transitionTo(ShipmentStatus.DELIVERED, "Front Porch", "Delivered to recipient");
        assertThat(shipment.getStatus()).isEqualTo(ShipmentStatus.DELIVERED);
        assertThat(shipment.getDeliveredAt()).isNotNull();
        assertThat(shipment.getEvents())
                .extracting(ShipmentEvent::getStatus)
                .containsExactly(
                        ShipmentStatus.LABEL_CREATED,
                        ShipmentStatus.IN_TRANSIT,
                        ShipmentStatus.OUT_FOR_DELIVERY,
                        ShipmentStatus.DELIVERED
                );
    }

    @Test
    void invalidLifecycleTransitionsThrowInvalidShipmentStateException() {
        Shipment shipment = Shipment.create(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "FASTSHIP",
                "TRK-INVALID1",
                "{}",
                null,
                null
        );

        assertThatThrownBy(() -> shipment.transitionTo(ShipmentStatus.OUT_FOR_DELIVERY, "Hub", "Skip"))
                .isInstanceOf(InvalidShipmentStateException.class);
        assertThatThrownBy(() -> shipment.transitionTo(ShipmentStatus.DELIVERED, "Home", "Skip"))
                .isInstanceOf(InvalidShipmentStateException.class);
        assertThatThrownBy(() -> shipment.transitionTo(ShipmentStatus.LABEL_CREATED, "Hub", "Same"))
                .isInstanceOf(InvalidShipmentStateException.class);
        assertThatThrownBy(() -> shipment.transitionTo(null, "Hub", "Null"))
                .isInstanceOf(InvalidShipmentStateException.class);

        shipment.transitionTo(ShipmentStatus.IN_TRANSIT, "Hub", "Shipped");
        assertThatThrownBy(() -> shipment.transitionTo(ShipmentStatus.LABEL_CREATED, "Hub", "Backward"))
                .isInstanceOf(InvalidShipmentStateException.class);
        assertThatThrownBy(() -> shipment.transitionTo(ShipmentStatus.DELIVERED, "Home", "Skip"))
                .isInstanceOf(InvalidShipmentStateException.class);

        shipment.transitionTo(ShipmentStatus.OUT_FOR_DELIVERY, "Depot", "Out");
        shipment.transitionTo(ShipmentStatus.DELIVERED, "Door", "Done");
        assertThatThrownBy(() -> shipment.transitionTo(ShipmentStatus.IN_TRANSIT, "Hub", "Terminal"))
                .isInstanceOf(InvalidShipmentStateException.class);
    }
}
