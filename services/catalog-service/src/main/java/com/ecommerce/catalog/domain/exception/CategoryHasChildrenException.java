package com.ecommerce.catalog.domain.exception;

import com.ecommerce.common.exception.BusinessRuleException;

import java.util.UUID;

public class CategoryHasChildrenException extends BusinessRuleException {

    public CategoryHasChildrenException(UUID categoryId) {
        super("CATEGORY_HAS_CHILDREN", "Cannot delete category with existing child categories or products: " + categoryId);
    }
}
