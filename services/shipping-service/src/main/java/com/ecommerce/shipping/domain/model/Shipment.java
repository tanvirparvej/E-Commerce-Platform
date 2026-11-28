package com.ecommerce.shipping.domain.model;

import com.ecommerce.shipping.domain.exception.InvalidShipmentStateException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Write-side Shipment aggregate root managing carrier tracking numbers and lifecycle transitions.
 */
@Entity
@Table(name = "shipments")
public class Shipment {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "order_id", nullable = false, unique = true, updatable = false)
    private UUID orderId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "carrier", nullable = false, length = 64)
    private String carrier;

    @Column(name = "tracking_number", nullable = false, unique = true, length = 64)
    private String trackingNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ShipmentStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "address_json", nullable = false, columnDefinition = "jsonb")
    private String addressJson;

    @Column(name = "shipped_at")
    private Instant shippedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("occurredAt ASC")
    private List<ShipmentEvent> events = new ArrayList<>();

    protected Shipment() {
    }

    private Shipment(
            UUID id,
            UUID orderId,
            UUID userId,
            String carrier,
            String trackingNumber,
            String addressJson
    ) {
        Instant now = Instant.now();
        this.id = id != null ? id : UUID.randomUUID();
        this.orderId = orderId;
        this.userId = userId;
        this.carrier = carrier;
        this.trackingNumber = trackingNumber;
        this.status = ShipmentStatus.LABEL_CREATED;
        this.addressJson = addressJson;
        // Leave version null so Hibernate treats the entity with pre-assigned UUID as transient/new.
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static Shipment create(
            UUID orderId,
            UUID userId,
            String carrier,
            String trackingNumber,
            String addressJson,
            String initialLocation,
            String initialDescription
    ) {
        if (orderId == null) {
            throw new InvalidShipmentStateException("INVALID_SHIPMENT_ORDER", "orderId is required");
        }
        if (userId == null) {
            throw new InvalidShipmentStateException("INVALID_SHIPMENT_USER", "userId is required");
        }
        if (trackingNumber == null || trackingNumber.isBlank()) {
            throw new InvalidShipmentStateException("INVALID_TRACKING_NUMBER", "trackingNumber is required");
        }
        String resolvedCarrier = (carrier != null && !carrier.isBlank()) ? carrier.trim() : "FASTSHIP";
        String resolvedAddress = (addressJson != null && !addressJson.isBlank()) ? addressJson : "{}";
        Shipment shipment = new Shipment(
                UUID.randomUUID(),
                orderId,
                userId,
                resolvedCarrier,
                trackingNumber.trim(),
                resolvedAddress
        );
        shipment.recordEvent(
                ShipmentStatus.LABEL_CREATED,
                initialLocation != null ? initialLocation : "Fulfillment Center",
                initialDescription != null ? initialDescription : "Shipping label created; awaiting carrier pickup",
                shipment.createdAt
        );
        return shipment;
    }

    public void transitionTo(ShipmentStatus targetStatus, String location, String description) {
        if (targetStatus == null) {
            throw new InvalidShipmentStateException("Target shipment status is required");
        }
        if (!this.status.canTransitionTo(targetStatus)) {
            throw new InvalidShipmentStateException(
                    "Invalid shipment status transition from " + this.status + " to " + targetStatus
            );
        }
        Instant now = Instant.now();
        this.status = targetStatus;
        this.updatedAt = now;
        if (targetStatus == ShipmentStatus.IN_TRANSIT) {
            this.shippedAt = now;
        } else if (targetStatus == ShipmentStatus.DELIVERED) {
            this.deliveredAt = now;
        }
        String normalizedLocation = normalizeOptionalText(location);
        String normalizedDescription = normalizeOptionalText(description);
        if (normalizedDescription == null) {
            normalizedDescription = defaultDescriptionFor(targetStatus);
        }
        recordEvent(targetStatus, normalizedLocation, normalizedDescription, now);
    }

    private void recordEvent(ShipmentStatus eventStatus, String location, String description, Instant occurredAt) {
        this.events.add(new ShipmentEvent(UUID.randomUUID(), this, eventStatus, location, description, occurredAt));
    }

    private static String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String defaultDescriptionFor(ShipmentStatus status) {
        return switch (status) {
            case LABEL_CREATED -> "Shipping label created";
            case IN_TRANSIT -> "Shipment departed origin facility and is in transit";
            case OUT_FOR_DELIVERY -> "Shipment is out for delivery";
            case DELIVERED -> "Shipment delivered to recipient";
        };
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getCarrier() {
        return carrier;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public ShipmentStatus getStatus() {
        return status;
    }

    public String getAddressJson() {
        return addressJson;
    }

    public Instant getShippedAt() {
        return shippedAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<ShipmentEvent> getEvents() {
        return Collections.unmodifiableList(events);
    }
}
