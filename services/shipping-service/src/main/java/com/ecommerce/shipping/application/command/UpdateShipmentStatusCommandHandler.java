package com.ecommerce.shipping.application.command;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.shipping.api.dto.ShipmentResponse;
import com.ecommerce.shipping.domain.exception.ShipmentNotFoundException;
import com.ecommerce.shipping.domain.model.Shipment;
import com.ecommerce.shipping.domain.model.ShipmentStatus;
import com.ecommerce.shipping.domain.repository.ShipmentWriteRepository;
import com.ecommerce.shipping.infrastructure.messaging.ShippingOutboxRecorder;
import com.ecommerce.shipping.infrastructure.messaging.ShippingTopicConstants;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CQRS Write handler validating shipment lifecycle transitions and emitting Saga tracking events via outbox.
 */
@Service
public class UpdateShipmentStatusCommandHandler {

    private final ShipmentWriteRepository shipmentWriteRepository;
    private final ShippingOutboxRecorder outboxRecorder;

    public UpdateShipmentStatusCommandHandler(
            ShipmentWriteRepository shipmentWriteRepository,
            ShippingOutboxRecorder outboxRecorder
    ) {
        this.shipmentWriteRepository = shipmentWriteRepository;
        this.outboxRecorder = outboxRecorder;
    }

    @Transactional
    public ShipmentResponse handle(UpdateShipmentStatusCommand command) {
        Shipment shipment = shipmentWriteRepository.findById(command.shipmentId())
                .orElseThrow(() -> ShipmentNotFoundException.forId(command.shipmentId()));

        shipment.transitionTo(command.targetStatus(), command.location(), command.description());
        Shipment saved = shipmentWriteRepository.save(shipment);

        String resolvedCorrelation = CorrelationIdConstants.getOrGenerate(command.correlationId());
        if (command.targetStatus() == ShipmentStatus.IN_TRANSIT) {
            outboxRecorder.enqueueStatusEvent(ShippingTopicConstants.SHIPPING_DISPATCHED, saved, resolvedCorrelation);
        } else if (command.targetStatus() == ShipmentStatus.DELIVERED) {
            outboxRecorder.enqueueStatusEvent(ShippingTopicConstants.SHIPPING_DELIVERED, saved, resolvedCorrelation);
        }

        return ShipmentResponse.from(saved);
    }
}
