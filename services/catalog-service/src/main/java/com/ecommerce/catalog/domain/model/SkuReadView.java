package com.ecommerce.catalog.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * CQRS denormalized SKU read projection for fast batch lookups by cart-service and order-service.
 */
@Entity
@Table(name = "sku_read_view")
public class SkuReadView {

    @Id
    @Column(name = "sku", nullable = false, length = 100)
    private String sku;

    @Column(name = "variant_id", nullable = false, unique = true)
    private UUID variantId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "product_name", nullable = false, length = 255)
    private String productName;

    @Column(name = "slug", nullable = false, length = 220)
    private String slug;

    @Column(name = "price_cents", nullable = false)
    private long priceCents;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "image_url", length = 1000)
    private String imageUrl;

    @Column(name = "in_stock", nullable = false)
    private boolean inStock;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SkuReadView() {
    }

    public SkuReadView(
            String sku,
            UUID variantId,
            UUID productId,
            String productName,
            String slug,
            long priceCents,
            String currency,
            String imageUrl,
            boolean inStock,
            boolean active
    ) {
        this.sku = sku;
        this.variantId = variantId;
        this.productId = productId;
        this.productName = productName;
        this.slug = slug;
        this.priceCents = priceCents;
        this.currency = currency;
        this.imageUrl = imageUrl;
        this.inStock = inStock;
        this.active = active;
        this.updatedAt = Instant.now();
    }

    public void updateStock(boolean inStock) {
        this.inStock = inStock;
        this.updatedAt = Instant.now();
    }

    public String getSku() {
        return sku;
    }

    public UUID getVariantId() {
        return variantId;
    }

    public UUID getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public String getSlug() {
        return slug;
    }

    public long getPriceCents() {
        return priceCents;
    }

    public String getCurrency() {
        return currency;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public boolean isInStock() {
        return inStock;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
