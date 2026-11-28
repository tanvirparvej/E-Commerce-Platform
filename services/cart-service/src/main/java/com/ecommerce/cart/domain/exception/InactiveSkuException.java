package com.ecommerce.cart.domain.exception;

import com.ecommerce.common.exception.BusinessRuleException;

/**
 * Thrown when a SKU exists in catalog-service but is inactive/unavailable for purchase.
 */
public class InactiveSkuException extends BusinessRuleException {

    public InactiveSkuException(String sku) {
        super("SKU_INACTIVE", "SKU '" + sku + "' is currently inactive");
    }
}
