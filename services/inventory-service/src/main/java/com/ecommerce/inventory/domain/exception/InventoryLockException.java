package com.ecommerce.inventory.domain.exception;

import com.ecommerce.common.exception.ConflictException;

/**
 * Thrown when a distributed Redis lock for an inventory SKU cannot be acquired in time.
 */
public class InventoryLockException extends ConflictException {

    public InventoryLockException(String message) {
        super("INVENTORY_LOCK_CONFLICT", message);
    }
}
