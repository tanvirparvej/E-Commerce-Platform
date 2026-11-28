package com.ecommerce.inventory.domain.repository;

import com.ecommerce.inventory.api.dto.InventoryAvailabilityResponse;
import com.ecommerce.inventory.domain.model.InventoryItem;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * CQRS Read-side projection repository returning immutable availability DTOs without exposing write aggregates.
 */
public interface InventoryReadRepository extends Repository<InventoryItem, UUID> {

    @Query("""
            SELECT new com.ecommerce.inventory.api.dto.InventoryAvailabilityResponse(
                i.sku,
                i.warehouseCode,
                i.availableQty,
                i.reservedQty,
                (i.availableQty > 0)
            )
            FROM InventoryItem i
            WHERE i.sku = :sku
            """)
    Optional<InventoryAvailabilityResponse> findAvailabilityBySku(@Param("sku") String sku);

    @Query("""
            SELECT new com.ecommerce.inventory.api.dto.InventoryAvailabilityResponse(
                i.sku,
                i.warehouseCode,
                i.availableQty,
                i.reservedQty,
                (i.availableQty > 0)
            )
            FROM InventoryItem i
            WHERE i.sku IN :skus
            """)
    List<InventoryAvailabilityResponse> findAvailabilityBySkuIn(@Param("skus") Collection<String> skus);
}
