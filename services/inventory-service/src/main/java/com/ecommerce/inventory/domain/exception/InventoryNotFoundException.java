package com.ecommerce.inventory.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

/**
 * Thrown when an inventory record for a requested SKU cannot be found.
 */
public class InventoryNotFoundException extends ResourceNotFoundException {

    public InventoryNotFoundException(String sku) {
        super("SKU_NOT_FOUND", "Inventory item not found for SKU: " + sku);
    }
}
