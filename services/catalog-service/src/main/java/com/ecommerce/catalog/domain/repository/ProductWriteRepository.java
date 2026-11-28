package com.ecommerce.catalog.domain.repository;

import com.ecommerce.catalog.domain.model.Product;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductWriteRepository extends JpaRepository<Product, UUID> {

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    boolean existsByCategoryId(UUID categoryId);

    @EntityGraph(attributePaths = {"variants", "images"})
    Optional<Product> findDetailedById(UUID id);

    List<Product> findByCategoryId(UUID categoryId);
}
