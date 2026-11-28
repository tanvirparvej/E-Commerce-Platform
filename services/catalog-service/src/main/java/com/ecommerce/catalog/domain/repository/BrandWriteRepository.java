package com.ecommerce.catalog.domain.repository;

import com.ecommerce.catalog.domain.model.Brand;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BrandWriteRepository extends JpaRepository<Brand, UUID> {
}
