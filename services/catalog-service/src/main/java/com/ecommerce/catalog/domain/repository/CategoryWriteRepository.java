package com.ecommerce.catalog.domain.repository;

import com.ecommerce.catalog.domain.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryWriteRepository extends JpaRepository<Category, UUID> {

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    boolean existsByParentId(UUID parentId);

    Optional<Category> findBySlug(String slug);

    List<Category> findByPathStartingWith(String pathPrefix);
}
