package com.ecommerce.catalog.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Write-side SKU / ProductVariant entity.
 */
@Entity
@Table(name = "product_variants")
public class ProductVariant {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "sku", nullable = false, unique = true, length = 100)
    private String sku;

    @Column(name = "title", length = 255)
    private String title;

    @Column(name = "price_cents", nullable = false)
    private long priceCents;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attributes", nullable = false, columnDefinition = "jsonb")
    private String attributesJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private VariantStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProductVariant() {
    }

    public ProductVariant(
            UUID id,
            Product product,
            String sku,
            String title,
            long priceCents,
            String currency,
            String attributesJson,
            VariantStatus status
    ) {
        Instant now = Instant.now();
        this.id = id != null ? id : UUID.randomUUID();
        this.product = product;
        this.sku = sku;
        this.title = title;
        this.priceCents = priceCents;
        this.currency = currency != null && !currency.isBlank() ? currency.toUpperCase() : "USD";
        this.attributesJson = attributesJson != null && !attributesJson.isBlank() ? attributesJson : "{}";
        this.status = status != null ? status : VariantStatus.ACTIVE;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public long updateDetails(String title, long priceCents, String currency, String attributesJson, VariantStatus status) {
        long previousPrice = this.priceCents;
        this.title = title;
        this.priceCents = priceCents;
        this.currency = currency != null && !currency.isBlank() ? currency.toUpperCase() : this.currency;
        this.attributesJson = attributesJson != null && !attributesJson.isBlank() ? attributesJson : "{}";
        if (status != null) {
            this.status = status;
        }
        this.updatedAt = Instant.now();
        return previousPrice;
    }

    public UUID getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public String getSku() {
        return sku;
    }

    public String getTitle() {
        return title;
    }

    public long getPriceCents() {
        return priceCents;
    }

    public String getCurrency() {
        return currency;
    }

    public String getAttributesJson() {
        return attributesJson;
    }

    public VariantStatus getStatus() {
        return status;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
