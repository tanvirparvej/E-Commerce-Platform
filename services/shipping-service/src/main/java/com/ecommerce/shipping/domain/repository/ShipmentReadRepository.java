package com.ecommerce.shipping.domain.repository;

import com.ecommerce.shipping.domain.model.Shipment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * CQRS Read-side repository for querying {@link Shipment} tracking views and milestone events.
 */
public interface ShipmentReadRepository extends Repository<Shipment, UUID> {

    @EntityGraph(attributePaths = "events")
    Optional<Shipment> findWithEventsByOrderId(UUID orderId);
}
