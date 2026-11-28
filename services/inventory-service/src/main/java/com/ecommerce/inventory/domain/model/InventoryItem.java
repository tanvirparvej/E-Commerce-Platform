package com.ecommerce.inventory.domain.model;

import com.ecommerce.inventory.domain.exception.InsufficientStockException;
import com.ecommerce.inventory.domain.exception.InvalidInventoryStateException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/**
 * Write-side aggregate representing stock quantities for a single SKU in a warehouse.
 */
@Entity
@Table(name = "inventory_items")
public class InventoryItem {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "sku", nullable = false, unique = true, length = 120)
    private String sku;

    @Column(name = "warehouse_code", nullable = false, length = 64)
    private String warehouseCode;

    @Column(name = "available_qty", nullable = false)
    private int availableQty;

    @Column(name = "reserved_qty", nullable = false)
    private int reservedQty;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InventoryItem() {
    }

    public InventoryItem(UUID id, String sku, String warehouseCode, int availableQty, int reservedQty) {
        if (availableQty < 0 || reservedQty < 0) {
            throw new InvalidInventoryStateException("NEGATIVE_QUANTITY", "Quantities must be non-negative");
        }
        Instant now = Instant.now();
        this.id = id != null ? id : UUID.randomUUID();
        this.sku = sku;
        this.warehouseCode = (warehouseCode != null && !warehouseCode.isBlank()) ? warehouseCode.trim() : "DEFAULT";
        this.availableQty = availableQty;
        this.reservedQty = reservedQty;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean canReserve(int quantity) {
        return quantity > 0 && availableQty >= quantity;
    }

    public void reserve(int quantity) {
        if (quantity <= 0) {
            throw new InvalidInventoryStateException("INVALID_QUANTITY", "Reservation quantity must be positive");
        }
        if (availableQty < quantity) {
            throw new InsufficientStockException(
                    "Insufficient available stock for SKU " + sku + ": requested=" + quantity + ", available=" + availableQty
            );
        }
        this.availableQty -= quantity;
        this.reservedQty += quantity;
        this.updatedAt = Instant.now();
    }

    public void commitReserved(int quantity) {
        if (quantity <= 0) {
            throw new InvalidInventoryStateException("INVALID_QUANTITY", "Commit quantity must be positive");
        }
        if (reservedQty < quantity) {
            throw new InsufficientStockException(
                    "Insufficient reserved stock to commit for SKU " + sku + ": requested=" + quantity + ", reserved=" + reservedQty
            );
        }
        this.reservedQty -= quantity;
        this.updatedAt = Instant.now();
    }

    public void releaseReserved(int quantity) {
        if (quantity <= 0) {
            throw new InvalidInventoryStateException("INVALID_QUANTITY", "Release quantity must be positive");
        }
        if (reservedQty < quantity) {
            throw new InsufficientStockException(
                    "Insufficient reserved stock to release for SKU " + sku + ": requested=" + quantity + ", reserved=" + reservedQty
            );
        }
        this.reservedQty -= quantity;
        this.availableQty += quantity;
        this.updatedAt = Instant.now();
    }

    public void adjustAvailable(int delta) {
        if (delta == 0) {
            throw new InvalidInventoryStateException("INVALID_STOCK_DELTA", "Stock adjustment delta must not be zero");
        }
        int nextAvailable = this.availableQty + delta;
        if (nextAvailable < 0) {
            throw new InsufficientStockException(
                    "Adjustment results in negative available stock for SKU " + sku + ": current=" + availableQty + ", delta=" + delta
            );
        }
        this.availableQty = nextAvailable;
        this.updatedAt = Instant.now();
    }

    public void updateWarehouseCodeIfProvided(String warehouseCode) {
        if (warehouseCode != null && !warehouseCode.isBlank()) {
            this.warehouseCode = warehouseCode.trim();
            this.updatedAt = Instant.now();
        }
    }

    public boolean isInStock() {
        return availableQty > 0;
    }

    public UUID getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getWarehouseCode() {
        return warehouseCode;
    }

    public int getAvailableQty() {
        return availableQty;
    }

    public int getReservedQty() {
        return reservedQty;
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
}
