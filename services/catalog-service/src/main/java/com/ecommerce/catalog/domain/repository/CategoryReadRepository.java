package com.ecommerce.catalog.domain.repository;

import com.ecommerce.catalog.domain.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Read-side query repository for building the hierarchical category tree projection.
 */
public interface CategoryReadRepository extends JpaRepository<Category, UUID> {

    List<Category> findByActiveTrueOrderBySortOrderAscNameAsc();
}
