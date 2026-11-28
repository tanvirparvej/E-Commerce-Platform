package com.ecommerce.catalog.domain.repository;

import com.ecommerce.catalog.domain.model.ProductReadView;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class ProductReadRepositoryImpl implements ProductReadRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @SuppressWarnings("unchecked")
    public Page<ProductReadView> searchProducts(
            String queryText,
            String category,
            String brand,
            Long minPriceCents,
            Long maxPriceCents,
            String sort,
            Pageable pageable
    ) {
        StringBuilder where = new StringBuilder(" WHERE status = 'ACTIVE'");
        Map<String, Object> params = new HashMap<>();

        boolean hasQuery = queryText != null && !queryText.isBlank();
        if (hasQuery) {
            where.append(" AND search_vector @@ plainto_tsquery('english', :q)");
            params.put("q", queryText.trim());
        }
        if (category != null && !category.isBlank()) {
            String normalizedCat = category.trim().toLowerCase();
            if (!normalizedCat.startsWith("/")) {
                normalizedCat = "/" + normalizedCat;
            }
            where.append(" AND (LOWER(category_path) = :catExact OR LOWER(category_path) LIKE :catPrefix OR LOWER(category_path) LIKE :catSegment)");
            params.put("catExact", normalizedCat);
            params.put("catPrefix", normalizedCat + "/%");
            params.put("catSegment", "%/" + category.trim().toLowerCase().replaceAll("^/+", "") + "%");
        }
        if (brand != null && !brand.isBlank()) {
            where.append(" AND LOWER(brand_name) = LOWER(:brand)");
            params.put("brand", brand.trim());
        }
        if (minPriceCents != null) {
            where.append(" AND max_price_cents >= :minPrice");
            params.put("minPrice", minPriceCents);
        }
        if (maxPriceCents != null) {
            where.append(" AND min_price_cents <= :maxPrice");
            params.put("maxPrice", maxPriceCents);
        }

        String orderBy = resolveOrderBy(sort, hasQuery);

        Query dataQuery = entityManager.createNativeQuery(
                "SELECT * FROM product_read_view" + where + orderBy,
                ProductReadView.class
        );
        Query countQuery = entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM product_read_view" + where
        );

        params.forEach((k, v) -> {
            dataQuery.setParameter(k, v);
            countQuery.setParameter(k, v);
        });

        dataQuery.setFirstResult((int) pageable.getOffset());
        dataQuery.setMaxResults(pageable.getPageSize());

        List<ProductReadView> results = dataQuery.getResultList();
        long total = ((Number) countQuery.getSingleResult()).longValue();
        return new PageImpl<>(results, pageable, total);
    }

    @Override
    public void upsertProjection(
            UUID productId,
            String slug,
            String name,
            String description,
            UUID categoryId,
            String categoryPath,
            UUID brandId,
            String brandName,
            long minPriceCents,
            long maxPriceCents,
            String currency,
            String primaryImage,
            boolean inStock,
            String status,
            String attributesJson,
            String variantsJson,
            String imagesJson
    ) {
        String sql = """
                INSERT INTO product_read_view (
                    product_id, slug, name, description, category_id, category_path,
                    brand_id, brand_name, min_price_cents, max_price_cents, currency,
                    primary_image, in_stock, status, attributes_json, variants_json,
                    images_json, search_vector, updated_at
                ) VALUES (
                    :productId, :slug, :name, :description, :categoryId, :categoryPath,
                    :brandId, :brandName, :minPriceCents, :maxPriceCents, :currency,
                    :primaryImage, :inStock, :status, CAST(:attributesJson AS jsonb), CAST(:variantsJson AS jsonb),
                    CAST(:imagesJson AS jsonb),
                    setweight(to_tsvector('english', coalesce(:name, '')), 'A') ||
                    setweight(to_tsvector('english', coalesce(:brandName, '')), 'B') ||
                    setweight(to_tsvector('english', coalesce(:categoryPath, '')), 'B') ||
                    setweight(to_tsvector('english', coalesce(:description, '')), 'C'),
                    NOW()
                )
                ON CONFLICT (product_id) DO UPDATE SET
                    slug = EXCLUDED.slug,
                    name = EXCLUDED.name,
                    description = EXCLUDED.description,
                    category_id = EXCLUDED.category_id,
                    category_path = EXCLUDED.category_path,
                    brand_id = EXCLUDED.brand_id,
                    brand_name = EXCLUDED.brand_name,
                    min_price_cents = EXCLUDED.min_price_cents,
                    max_price_cents = EXCLUDED.max_price_cents,
                    currency = EXCLUDED.currency,
                    primary_image = EXCLUDED.primary_image,
                    in_stock = EXCLUDED.in_stock,
                    status = EXCLUDED.status,
                    attributes_json = EXCLUDED.attributes_json,
                    variants_json = EXCLUDED.variants_json,
                    images_json = EXCLUDED.images_json,
                    search_vector = EXCLUDED.search_vector,
                    updated_at = NOW()
                """;

        entityManager.createNativeQuery(sql)
                .setParameter("productId", productId)
                .setParameter("slug", slug)
                .setParameter("name", name)
                .setParameter("description", description)
                .setParameter("categoryId", categoryId)
                .setParameter("categoryPath", categoryPath)
                .setParameter("brandId", brandId)
                .setParameter("brandName", brandName)
                .setParameter("minPriceCents", minPriceCents)
                .setParameter("maxPriceCents", maxPriceCents)
                .setParameter("currency", currency)
                .setParameter("primaryImage", primaryImage)
                .setParameter("inStock", inStock)
                .setParameter("status", status)
                .setParameter("attributesJson", attributesJson)
                .setParameter("variantsJson", variantsJson)
                .setParameter("imagesJson", imagesJson)
                .executeUpdate();
    }

    private String resolveOrderBy(String sort, boolean hasQuery) {
        if (sort == null || sort.isBlank()) {
            return hasQuery
                    ? " ORDER BY ts_rank(search_vector, plainto_tsquery('english', :q)) DESC, name ASC"
                    : " ORDER BY updated_at DESC, name ASC";
        }
        return switch (sort.trim().toLowerCase()) {
            case "price_asc" -> " ORDER BY min_price_cents ASC, name ASC";
            case "price_desc" -> " ORDER BY min_price_cents DESC, name ASC";
            case "name_asc" -> " ORDER BY name ASC";
            case "name_desc" -> " ORDER BY name DESC";
            case "newest" -> " ORDER BY updated_at DESC, name ASC";
            default -> hasQuery
                    ? " ORDER BY ts_rank(search_vector, plainto_tsquery('english', :q)) DESC, name ASC"
                    : " ORDER BY updated_at DESC, name ASC";
        };
    }
}
