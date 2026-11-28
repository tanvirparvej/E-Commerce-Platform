package com.ecommerce.inventory.application.command;

import com.ecommerce.inventory.domain.model.InventoryItem;
import com.ecommerce.inventory.domain.model.ProcessedEvent;
import com.ecommerce.inventory.domain.repository.InventoryWriteRepository;
import com.ecommerce.inventory.domain.repository.ProcessedEventRepository;
import com.ecommerce.inventory.infrastructure.cache.RedissonLockService;
import com.ecommerce.inventory.infrastructure.messaging.InventoryTopicConstants;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Initializes {@code inventory_items} with zero quantity when new product SKUs are created in catalog-service.
 */
@Component
public class InitializeStockCommandHandler {

    private final InventoryWriteRepository inventoryWriteRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final RedissonLockService lockService;
    private final InventoryTransactionRunner txRunner;

    public InitializeStockCommandHandler(
            InventoryWriteRepository inventoryWriteRepository,
            ProcessedEventRepository processedEventRepository,
            RedissonLockService lockService,
            InventoryTransactionRunner txRunner
    ) {
        this.inventoryWriteRepository = inventoryWriteRepository;
        this.processedEventRepository = processedEventRepository;
        this.lockService = lockService;
        this.txRunner = txRunner;
    }

    public void handle(InitializeStockCommand command) {
        if (command.eventId() != null && processedEventRepository.existsById(command.eventId())) {
            return;
        }
        List<String> normalizedSkus = command.skus() == null
                ? List.of()
                : command.skus().stream()
                        .filter(sku -> sku != null && !sku.isBlank())
                        .map(String::trim)
                        .distinct()
                        .toList();

        lockService.executeWithLocks(normalizedSkus, () -> txRunner.runInTransaction(() -> {
            if (command.eventId() != null && processedEventRepository.existsById(command.eventId())) {
                return;
            }
            if (!normalizedSkus.isEmpty()) {
                Set<String> existingSkus = inventoryWriteRepository.findBySkuIn(normalizedSkus).stream()
                        .map(InventoryItem::getSku)
                        .collect(Collectors.toSet());

                for (String sku : normalizedSkus) {
                    if (!existingSkus.contains(sku)) {
                        inventoryWriteRepository.save(new InventoryItem(
                                UUID.randomUUID(),
                                sku,
                                command.warehouseCode(),
                                0,
                                0
                        ));
                    }
                }
            }
            if (command.eventId() != null) {
                processedEventRepository.save(
                        new ProcessedEvent(command.eventId(), InventoryTopicConstants.CATALOG_PRODUCT_CREATED)
                );
            }
        }));
    }
}
