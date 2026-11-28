package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.CategoryWriteResponse;
import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.exception.CategoryNotFoundException;
import com.ecommerce.catalog.domain.exception.DuplicateSlugException;
import com.ecommerce.catalog.domain.exception.InvalidCatalogStateException;
import com.ecommerce.catalog.domain.model.Category;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.repository.CategoryWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductWriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UpdateCategoryCommandHandler {

    private final CategoryWriteRepository categoryRepository;
    private final ProductWriteRepository productRepository;
    private final ProductProjectionUpdater projectionUpdater;
    private final CatalogCommandSupport support;

    public UpdateCategoryCommandHandler(
            CategoryWriteRepository categoryRepository,
            ProductWriteRepository productRepository,
            ProductProjectionUpdater projectionUpdater,
            CatalogCommandSupport support
    ) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.projectionUpdater = projectionUpdater;
        this.support = support;
    }

    @Transactional
    public CategoryWriteResponse handle(UpdateCategoryCommand command) {
        Category category = categoryRepository.findById(command.categoryId())
                .orElseThrow(() -> new CategoryNotFoundException(command.categoryId()));

        String slug = support.normalizeSlug(command.slug());
        if (categoryRepository.existsBySlugAndIdNot(slug, category.getId())) {
            throw new DuplicateSlugException("Category", slug);
        }

        if (command.parentId() != null && command.parentId().equals(category.getId())) {
            throw new InvalidCatalogStateException("INVALID_CATEGORY_PARENT", "Category cannot be its own parent");
        }

        String oldPath = category.getPath();
        String newPath = "/" + slug;
        if (command.parentId() != null) {
            Category parent = categoryRepository.findById(command.parentId())
                    .orElseThrow(() -> new CategoryNotFoundException(command.parentId()));
            if (parent.getPath().equals(oldPath) || parent.getPath().startsWith(oldPath + "/")) {
                throw new InvalidCatalogStateException("CYCLIC_CATEGORY_PARENT", "Category cannot move under its own descendant");
            }
            newPath = parent.getPath() + "/" + slug;
        }

        category.update(
                command.name().trim(),
                slug,
                newPath,
                command.parentId(),
                command.description(),
                command.sortOrder(),
                command.active()
        );
        Category saved = categoryRepository.save(category);

        if (!oldPath.equals(newPath)) {
            List<Category> descendants = categoryRepository.findByPathStartingWith(oldPath + "/");
            for (Category child : descendants) {
                child.updatePath(newPath + child.getPath().substring(oldPath.length()));
                categoryRepository.save(child);
                resyncCategoryProducts(child);
            }
            resyncCategoryProducts(saved);
        }

        projectionUpdater.evictCategoryTree();
        return support.toCategoryResponse(saved);
    }

    private void resyncCategoryProducts(Category category) {
        List<Product> products = productRepository.findByCategoryId(category.getId());
        for (Product product : products) {
            projectionUpdater.syncProduct(product);
        }
    }
}
