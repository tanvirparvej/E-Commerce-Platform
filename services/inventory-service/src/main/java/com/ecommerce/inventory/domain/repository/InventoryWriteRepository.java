package com.ecommerce.inventory.domain.repository;

import com.ecommerce.inventory.domain.model.InventoryItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Write-side repository for {@link InventoryItem} aggregates.
 */
public interface InventoryWriteRepository extends JpaRepository<InventoryItem, UUID> {

    Optional<InventoryItem> findBySku(String sku);

    List<InventoryItem> findBySkuIn(Collection<String> skus);
}
