package com.ecommerce.shipping.domain.repository;

import com.ecommerce.shipping.domain.model.Shipment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * CQRS Write-side repository for {@link Shipment} aggregates.
 */
public interface ShipmentWriteRepository extends JpaRepository<Shipment, UUID> {

    Optional<Shipment> findByOrderId(UUID orderId);

    boolean existsByTrackingNumber(String trackingNumber);
}
