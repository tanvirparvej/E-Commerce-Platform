package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.exception.CategoryHasChildrenException;
import com.ecommerce.catalog.domain.exception.CategoryNotFoundException;
import com.ecommerce.catalog.domain.model.Category;
import com.ecommerce.catalog.domain.repository.CategoryWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductWriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeleteCategoryCommandHandler {

    private final CategoryWriteRepository categoryRepository;
    private final ProductWriteRepository productRepository;
    private final ProductProjectionUpdater projectionUpdater;

    public DeleteCategoryCommandHandler(
            CategoryWriteRepository categoryRepository,
            ProductWriteRepository productRepository,
            ProductProjectionUpdater projectionUpdater
    ) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.projectionUpdater = projectionUpdater;
    }

    @Transactional
    public void handle(DeleteCategoryCommand command) {
        Category category = categoryRepository.findById(command.categoryId())
                .orElseThrow(() -> new CategoryNotFoundException(command.categoryId()));

        if (categoryRepository.existsByParentId(category.getId()) || productRepository.existsByCategoryId(category.getId())) {
            throw new CategoryHasChildrenException(category.getId());
        }

        categoryRepository.delete(category);
        projectionUpdater.evictCategoryTree();
    }
}
