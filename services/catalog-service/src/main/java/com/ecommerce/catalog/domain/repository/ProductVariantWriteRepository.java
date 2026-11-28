package com.ecommerce.catalog.domain.repository;

import com.ecommerce.catalog.domain.model.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProductVariantWriteRepository extends JpaRepository<ProductVariant, UUID> {

    boolean existsBySku(String sku);
}
