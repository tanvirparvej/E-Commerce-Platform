package com.ecommerce.catalog.domain.repository;

import com.ecommerce.catalog.domain.model.SkuReadView;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SkuReadRepository extends JpaRepository<SkuReadView, String> {

    List<SkuReadView> findBySkuIn(Collection<String> skus);

    List<SkuReadView> findByProductId(UUID productId);

    void deleteByProductId(UUID productId);
}
