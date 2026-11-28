package com.ecommerce.shipping.application.command;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.shipping.api.dto.ShipmentResponse;
import com.ecommerce.shipping.domain.exception.InvalidShipmentStateException;
import com.ecommerce.shipping.domain.model.ProcessedEvent;
import com.ecommerce.shipping.domain.model.Shipment;
import com.ecommerce.shipping.domain.repository.ProcessedEventRepository;
import com.ecommerce.shipping.domain.repository.ShipmentWriteRepository;
import com.ecommerce.shipping.infrastructure.messaging.ShippingOutboxRecorder;
import com.ecommerce.shipping.infrastructure.messaging.ShippingTopicConstants;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * CQRS Write handler creating a shipment idempotently with a unique tracking number and {@code shipping.created} outbox event.
 */
@Service
public class CreateShipmentCommandHandler {

    private static final int MAX_TRACKING_ATTEMPTS = 5;

    private final ShipmentWriteRepository shipmentWriteRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ShippingOutboxRecorder outboxRecorder;
    private final String defaultCarrier;

    public CreateShipmentCommandHandler(
            ShipmentWriteRepository shipmentWriteRepository,
            ProcessedEventRepository processedEventRepository,
            ShippingOutboxRecorder outboxRecorder,
            @Value("${shipping.default-carrier:FASTSHIP}") String defaultCarrier
    ) {
        this.shipmentWriteRepository = shipmentWriteRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxRecorder = outboxRecorder;
        this.defaultCarrier = defaultCarrier;
    }

    @Transactional
    public ShipmentResponse handle(CreateShipmentCommand command) {
        if (command.orderId() == null) {
            throw new InvalidShipmentStateException("INVALID_SHIPMENT_ORDER", "orderId is required");
        }
        if (command.userId() == null) {
            throw new InvalidShipmentStateException("INVALID_SHIPMENT_USER", "userId is required");
        }

        if (command.eventId() != null && processedEventRepository.existsById(command.eventId())) {
            return shipmentWriteRepository.findByOrderId(command.orderId())
                    .map(ShipmentResponse::from)
                    .orElse(null);
        }

        if (command.eventId() != null) {
            processedEventRepository.save(new ProcessedEvent(command.eventId(), ShippingTopicConstants.SHIPPING_CREATE_CMD));
        }

        Optional<Shipment> existing = shipmentWriteRepository.findByOrderId(command.orderId());
        if (existing.isPresent()) {
            return ShipmentResponse.from(existing.get());
        }

        String trackingNumber = generateUniqueTrackingNumber();
        Shipment shipment = Shipment.create(
                command.orderId(),
                command.userId(),
                defaultCarrier,
                trackingNumber,
                command.shippingAddressJson(),
                "Fulfillment Center",
                "Shipping label created; awaiting carrier pickup"
        );
        Shipment saved = shipmentWriteRepository.save(shipment);

        String resolvedCorrelation = CorrelationIdConstants.getOrGenerate(command.correlationId());
        outboxRecorder.enqueueStatusEvent(ShippingTopicConstants.SHIPPING_CREATED, saved, resolvedCorrelation);

        return ShipmentResponse.from(saved);
    }

    private String generateUniqueTrackingNumber() {
        for (int attempt = 0; attempt < MAX_TRACKING_ATTEMPTS; attempt++) {
            String candidate = "TRK-" + UUID.randomUUID().toString()
                    .replace("-", "")
                    .substring(0, 12)
                    .toUpperCase(Locale.ROOT);
            if (!shipmentWriteRepository.existsByTrackingNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Failed to generate a unique tracking number after " + MAX_TRACKING_ATTEMPTS + " attempts");
    }
}
