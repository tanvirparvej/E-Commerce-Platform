package com.ecommerce.catalog.domain.exception;

import com.ecommerce.common.exception.BusinessRuleException;

public class InvalidCatalogStateException extends BusinessRuleException {

    public InvalidCatalogStateException(String errorCode, String message) {
        super(errorCode, message);
    }
}
