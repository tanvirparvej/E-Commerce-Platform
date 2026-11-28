package com.ecommerce.shipping.application.command;

import com.ecommerce.shipping.api.dto.ShipmentResponse;
import com.ecommerce.shipping.domain.exception.InvalidShipmentStateException;
import com.ecommerce.shipping.domain.exception.ShipmentNotFoundException;
import com.ecommerce.shipping.domain.model.Shipment;
import com.ecommerce.shipping.domain.model.ShipmentStatus;
import com.ecommerce.shipping.domain.model.ShippingOutboxEvent;
import com.ecommerce.shipping.domain.repository.ShipmentWriteRepository;
import com.ecommerce.shipping.domain.repository.ShippingOutboxRepository;
import com.ecommerce.shipping.infrastructure.messaging.ShippingOutboxRecorder;
import com.ecommerce.shipping.infrastructure.messaging.ShippingTopicConstants;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UpdateShipmentStatusCommandHandlerTest {

    @Mock
    private ShipmentWriteRepository shipmentWriteRepository;
    @Mock
    private ShippingOutboxRepository outboxRepository;

    private ObjectMapper objectMapper;
    private UpdateShipmentStatusCommandHandler handler;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        ShippingOutboxRecorder outboxRecorder = new ShippingOutboxRecorder(outboxRepository, objectMapper);
        handler = new UpdateShipmentStatusCommandHandler(shipmentWriteRepository, outboxRecorder);
    }

    @Test
    void advancesThroughLifecycleAndEmitsDispatchedAndDeliveredOutboxEvents() throws Exception {
        UUID orderId = UUID.randomUUID();
        Shipment shipment = Shipment.create(orderId, UUID.randomUUID(), "FASTSHIP", "TRK-TRACK999", "{}", null, null);
        when(shipmentWriteRepository.findById(shipment.getId())).thenReturn(Optional.of(shipment));
        when(shipmentWriteRepository.save(any(Shipment.class))).thenAnswer(inv -> inv.getArgument(0));

        // LABEL_CREATED -> IN_TRANSIT => emits shipping.dispatched
        ShipmentResponse inTransit = handler.handle(new UpdateShipmentStatusCommand(
                shipment.getId(), ShipmentStatus.IN_TRANSIT, "Dallas Hub", "Picked up by carrier", "corr-1"
        ));
        assertThat(inTransit.status()).isEqualTo(ShipmentStatus.IN_TRANSIT);
        assertThat(inTransit.shippedAt()).isNotNull();

        // IN_TRANSIT -> OUT_FOR_DELIVERY => no outbox event
        ShipmentResponse outForDelivery = handler.handle(new UpdateShipmentStatusCommand(
                shipment.getId(), ShipmentStatus.OUT_FOR_DELIVERY, "Local Depot", "Out for delivery", "corr-2"
        ));
        assertThat(outForDelivery.status()).isEqualTo(ShipmentStatus.OUT_FOR_DELIVERY);

        // OUT_FOR_DELIVERY -> DELIVERED => emits shipping.delivered
        ShipmentResponse delivered = handler.handle(new UpdateShipmentStatusCommand(
                shipment.getId(), ShipmentStatus.DELIVERED, "Front Door", "Signed by customer", "corr-3"
        ));
        assertThat(delivered.status()).isEqualTo(ShipmentStatus.DELIVERED);
        assertThat(delivered.deliveredAt()).isNotNull();
        assertThat(delivered.events()).hasSize(4);

        ArgumentCaptor<ShippingOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(ShippingOutboxEvent.class);
        verify(outboxRepository, times(2)).save(outboxCaptor.capture());

        ShippingOutboxEvent dispatchedEvent = outboxCaptor.getAllValues().get(0);
        assertThat(dispatchedEvent.getEventType()).isEqualTo(ShippingTopicConstants.SHIPPING_DISPATCHED);
        JsonNode dispatchedJson = objectMapper.readTree(dispatchedEvent.getPayload());
        assertThat(dispatchedJson.get("payload").get("orderId").asText()).isEqualTo(orderId.toString());
        assertThat(dispatchedJson.get("payload").get("trackingNumber").asText()).isEqualTo("TRK-TRACK999");

        ShippingOutboxEvent deliveredEvent = outboxCaptor.getAllValues().get(1);
        assertThat(deliveredEvent.getEventType()).isEqualTo(ShippingTopicConstants.SHIPPING_DELIVERED);
        JsonNode deliveredJson = objectMapper.readTree(deliveredEvent.getPayload());
        assertThat(deliveredJson.get("payload").get("orderId").asText()).isEqualTo(orderId.toString());
        assertThat(deliveredJson.get("payload").get("trackingNumber").asText()).isEqualTo("TRK-TRACK999");
    }

    @Test
    void rejectsInvalidTransitionWithoutSavingOrEnqueuingOutbox() {
        Shipment shipment = Shipment.create(UUID.randomUUID(), UUID.randomUUID(), "FASTSHIP", "TRK-ERR1", "{}", null, null);
        when(shipmentWriteRepository.findById(shipment.getId())).thenReturn(Optional.of(shipment));

        assertThatThrownBy(() -> handler.handle(new UpdateShipmentStatusCommand(
                shipment.getId(), ShipmentStatus.DELIVERED, "Home", "Skipped steps", "corr-bad"
        )))
                .isInstanceOf(InvalidShipmentStateException.class)
                .hasMessageContaining("LABEL_CREATED")
                .hasMessageContaining("DELIVERED");

        verify(shipmentWriteRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void throwsNotFoundWhenShipmentMissing() {
        UUID missingId = UUID.randomUUID();
        when(shipmentWriteRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new UpdateShipmentStatusCommand(
                missingId, ShipmentStatus.IN_TRANSIT, "Hub", "Test", "corr-404"
        )))
                .isInstanceOf(ShipmentNotFoundException.class);
    }
}
