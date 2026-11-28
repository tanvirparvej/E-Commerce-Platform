package com.ecommerce.shipping.application.command;

import com.ecommerce.shipping.api.dto.ShipmentResponse;
import com.ecommerce.shipping.domain.model.ProcessedEvent;
import com.ecommerce.shipping.domain.model.Shipment;
import com.ecommerce.shipping.domain.model.ShipmentStatus;
import com.ecommerce.shipping.domain.model.ShippingOutboxEvent;
import com.ecommerce.shipping.domain.repository.ProcessedEventRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreateShipmentCommandHandlerTest {

    @Mock
    private ShipmentWriteRepository shipmentWriteRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private ShippingOutboxRepository outboxRepository;

    private ObjectMapper objectMapper;
    private CreateShipmentCommandHandler handler;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        ShippingOutboxRecorder outboxRecorder = new ShippingOutboxRecorder(outboxRepository, objectMapper);
        handler = new CreateShipmentCommandHandler(
                shipmentWriteRepository,
                processedEventRepository,
                outboxRecorder,
                "FASTSHIP"
        );
    }

    @Test
    void createsShipmentWithTrackingNumberInitialEventAndShippingCreatedOutbox() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String addressJson = "{\"city\":\"Seattle\",\"postalCode\":\"98101\"}";

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(shipmentWriteRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(shipmentWriteRepository.existsByTrackingNumber(anyString())).thenReturn(false);
        when(shipmentWriteRepository.save(any(Shipment.class))).thenAnswer(inv -> inv.getArgument(0));

        ShipmentResponse response = handler.handle(
                new CreateShipmentCommand(eventId, orderId, userId, addressJson, "corr-ship-1")
        );

        assertThat(response.orderId()).isEqualTo(orderId);
        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.carrier()).isEqualTo("FASTSHIP");
        assertThat(response.trackingNumber()).startsWith("TRK-").hasSize(16);
        assertThat(response.status()).isEqualTo(ShipmentStatus.LABEL_CREATED);
        assertThat(response.events()).hasSize(1);
        assertThat(response.events().getFirst().status()).isEqualTo(ShipmentStatus.LABEL_CREATED);

        verify(processedEventRepository).save(any(ProcessedEvent.class));

        ArgumentCaptor<ShippingOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(ShippingOutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        ShippingOutboxEvent outbox = outboxCaptor.getValue();
        assertThat(outbox.getEventType()).isEqualTo(ShippingTopicConstants.SHIPPING_CREATED);
        assertThat(outbox.getAggregateId()).isEqualTo(orderId.toString());
        assertThat(outbox.getCorrelationId()).isEqualTo("corr-ship-1");

        JsonNode root = objectMapper.readTree(outbox.getPayload());
        assertThat(root.get("eventType").asText()).isEqualTo(ShippingTopicConstants.SHIPPING_CREATED);
        assertThat(root.get("producer").asText()).isEqualTo("shipping-service");
        assertThat(root.get("payload").get("orderId").asText()).isEqualTo(orderId.toString());
        assertThat(root.get("payload").get("trackingNumber").asText()).isEqualTo(response.trackingNumber());
    }

    @Test
    void isIdempotentWhenEventIdAlreadyProcessed() {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        Shipment existing = Shipment.create(orderId, UUID.randomUUID(), "FASTSHIP", "TRK-EXISTING01", "{}", null, null);

        when(processedEventRepository.existsById(eventId)).thenReturn(true);
        when(shipmentWriteRepository.findByOrderId(orderId)).thenReturn(Optional.of(existing));

        ShipmentResponse response = handler.handle(
                new CreateShipmentCommand(eventId, orderId, existing.getUserId(), "{}", "corr-dup")
        );

        assertThat(response.trackingNumber()).isEqualTo("TRK-EXISTING01");
        verify(shipmentWriteRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void isIdempotentWhenOrderAlreadyHasShipmentUnderDifferentEventId() {
        UUID newEventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        Shipment existing = Shipment.create(orderId, UUID.randomUUID(), "FASTSHIP", "TRK-EXISTING02", "{}", null, null);

        when(processedEventRepository.existsById(newEventId)).thenReturn(false);
        when(shipmentWriteRepository.findByOrderId(orderId)).thenReturn(Optional.of(existing));

        ShipmentResponse response = handler.handle(
                new CreateShipmentCommand(newEventId, orderId, existing.getUserId(), "{}", "corr-dup-order")
        );

        assertThat(response.trackingNumber()).isEqualTo("TRK-EXISTING02");
        verify(processedEventRepository).save(any(ProcessedEvent.class));
        verify(shipmentWriteRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }
}
