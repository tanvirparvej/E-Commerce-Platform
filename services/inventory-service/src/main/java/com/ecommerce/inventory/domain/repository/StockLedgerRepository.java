package com.ecommerce.inventory.domain.repository;

import com.ecommerce.inventory.domain.model.StockLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Append-only repository for {@link StockLedgerEntry} audit entries.
 */
public interface StockLedgerRepository extends JpaRepository<StockLedgerEntry, UUID> {
}
