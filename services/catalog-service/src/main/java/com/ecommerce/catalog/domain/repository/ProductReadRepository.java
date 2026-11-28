package com.ecommerce.catalog.domain.repository;

import com.ecommerce.catalog.domain.model.ProductReadView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ProductReadRepository extends JpaRepository<ProductReadView, UUID>, ProductReadRepositoryCustom {

    Optional<ProductReadView> findBySlugAndStatus(String slug, String status);

    @Modifying
    @Query("UPDATE ProductReadView p SET p.inStock = :inStock, p.updatedAt = CURRENT_TIMESTAMP WHERE p.productId = :productId")
    void updateInStock(@Param("productId") UUID productId, @Param("inStock") boolean inStock);
}
