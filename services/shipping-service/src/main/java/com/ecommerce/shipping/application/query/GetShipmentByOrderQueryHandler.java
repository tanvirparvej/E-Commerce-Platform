package com.ecommerce.shipping.application.query;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.shipping.api.dto.ShipmentResponse;
import com.ecommerce.shipping.domain.exception.ShipmentNotFoundException;
import com.ecommerce.shipping.domain.model.Shipment;
import com.ecommerce.shipping.domain.repository.ShipmentReadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CQRS Read handler returning shipment status and milestone events after verifying ownership or admin role.
 */
@Service
public class GetShipmentByOrderQueryHandler {

    private final ShipmentReadRepository shipmentReadRepository;

    public GetShipmentByOrderQueryHandler(ShipmentReadRepository shipmentReadRepository) {
        this.shipmentReadRepository = shipmentReadRepository;
    }

    @Transactional(readOnly = true)
    public ShipmentResponse handle(GetShipmentByOrderQuery query) {
        Shipment shipment = shipmentReadRepository.findWithEventsByOrderId(query.orderId())
                .orElseThrow(() -> ShipmentNotFoundException.forOrder(query.orderId()));

        if (!query.admin() && !shipment.getUserId().equals(query.requesterId())) {
            throw new ForbiddenException(
                    "SHIPMENT_ACCESS_DENIED",
                    "You do not have permission to view this shipment"
            );
        }

        return ShipmentResponse.from(shipment);
    }
}
