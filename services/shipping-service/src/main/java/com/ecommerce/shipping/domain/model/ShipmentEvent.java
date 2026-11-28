package com.ecommerce.shipping.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable tracking milestone recorded during a shipment's lifecycle.
 */
@Entity
@Table(name = "shipment_events")
public class ShipmentEvent {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipment_id", nullable = false, updatable = false)
    private Shipment shipment;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, updatable = false, length = 32)
    private ShipmentStatus status;

    @Column(name = "location", updatable = false, length = 200)
    private String location;

    @Column(name = "description", updatable = false, length = 500)
    private String description;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected ShipmentEvent() {
    }

    ShipmentEvent(
            UUID id,
            Shipment shipment,
            ShipmentStatus status,
            String location,
            String description,
            Instant occurredAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.shipment = shipment;
        this.status = status;
        this.location = location;
        this.description = description;
        this.occurredAt = occurredAt != null ? occurredAt : Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Shipment getShipment() {
        return shipment;
    }

    public ShipmentStatus getStatus() {
        return status;
    }

    public String getLocation() {
        return location;
    }

    public String getDescription() {
        return description;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
