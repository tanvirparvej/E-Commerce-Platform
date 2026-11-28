package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.CategoryWriteResponse;
import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.exception.CategoryNotFoundException;
import com.ecommerce.catalog.domain.exception.DuplicateSlugException;
import com.ecommerce.catalog.domain.model.Category;
import com.ecommerce.catalog.domain.repository.CategoryWriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CreateCategoryCommandHandler {

    private final CategoryWriteRepository categoryRepository;
    private final ProductProjectionUpdater projectionUpdater;
    private final CatalogCommandSupport support;

    public CreateCategoryCommandHandler(
            CategoryWriteRepository categoryRepository,
            ProductProjectionUpdater projectionUpdater,
            CatalogCommandSupport support
    ) {
        this.categoryRepository = categoryRepository;
        this.projectionUpdater = projectionUpdater;
        this.support = support;
    }

    @Transactional
    public CategoryWriteResponse handle(CreateCategoryCommand command) {
        String slug = support.normalizeSlug(command.slug());
        if (categoryRepository.existsBySlug(slug)) {
            throw new DuplicateSlugException("Category", slug);
        }

        String path = "/" + slug;
        if (command.parentId() != null) {
            Category parent = categoryRepository.findById(command.parentId())
                    .orElseThrow(() -> new CategoryNotFoundException(command.parentId()));
            path = parent.getPath() + "/" + slug;
        }

        Category category = new Category(
                UUID.randomUUID(),
                command.name().trim(),
                slug,
                path,
                command.parentId(),
                command.description(),
                command.sortOrder()
        );
        Category saved = categoryRepository.save(category);
        projectionUpdater.evictCategoryTree();
        return support.toCategoryResponse(saved);
    }
}
