package com.ecommerce.catalog.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * CQRS denormalized read projection for catalog product search and detail views.
 */
@Entity
@Table(name = "product_read_view")
public class ProductReadView {

    @Id
    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "slug", nullable = false, unique = true, length = 220)
    private String slug;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "category_path", nullable = false, length = 500)
    private String categoryPath;

    @Column(name = "brand_id")
    private UUID brandId;

    @Column(name = "brand_name", length = 150)
    private String brandName;

    @Column(name = "min_price_cents", nullable = false)
    private long minPriceCents;

    @Column(name = "max_price_cents", nullable = false)
    private long maxPriceCents;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "primary_image", length = 1000)
    private String primaryImage;

    @Column(name = "in_stock", nullable = false)
    private boolean inStock;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attributes_json", nullable = false, columnDefinition = "jsonb")
    private String attributesJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "variants_json", nullable = false, columnDefinition = "jsonb")
    private String variantsJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "images_json", nullable = false, columnDefinition = "jsonb")
    private String imagesJson;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProductReadView() {
    }

    public UUID getProductId() {
        return productId;
    }

    public String getSlug() {
        return slug;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public String getCategoryPath() {
        return categoryPath;
    }

    public UUID getBrandId() {
        return brandId;
    }

    public String getBrandName() {
        return brandName;
    }

    public long getMinPriceCents() {
        return minPriceCents;
    }

    public long getMaxPriceCents() {
        return maxPriceCents;
    }

    public String getCurrency() {
        return currency;
    }

    public String getPrimaryImage() {
        return primaryImage;
    }

    public boolean isInStock() {
        return inStock;
    }

    public String getStatus() {
        return status;
    }

    public String getAttributesJson() {
        return attributesJson;
    }

    public String getVariantsJson() {
        return variantsJson;
    }

    public String getImagesJson() {
        return imagesJson;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
