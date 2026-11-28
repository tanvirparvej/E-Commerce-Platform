package com.ecommerce.catalog.application.query;

import com.ecommerce.catalog.api.dto.CategoryNodeResponse;
import com.ecommerce.catalog.domain.model.Category;
import com.ecommerce.catalog.domain.repository.CategoryReadRepository;
import com.ecommerce.catalog.infrastructure.cache.CatalogCacheService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class GetCategoryTreeQueryHandler {

    private final CategoryReadRepository categoryReadRepository;
    private final CatalogCacheService cacheService;

    public GetCategoryTreeQueryHandler(
            CategoryReadRepository categoryReadRepository,
            CatalogCacheService cacheService
    ) {
        this.categoryReadRepository = categoryReadRepository;
        this.cacheService = cacheService;
    }

    @Transactional(readOnly = true)
    public List<CategoryNodeResponse> handle(GetCategoryTreeQuery query) {
        Optional<List<CategoryNodeResponse>> cached = cacheService.getCategoryTree();
        if (cached.isPresent()) {
            return cached.get();
        }

        List<Category> activeCategories = categoryReadRepository.findByActiveTrueOrderBySortOrderAscNameAsc();
        List<CategoryNodeResponse> tree = buildTree(activeCategories);
        cacheService.putCategoryTree(tree);
        return tree;
    }

    private List<CategoryNodeResponse> buildTree(List<Category> categories) {
        Map<UUID, List<Category>> childrenByParent = new LinkedHashMap<>();
        List<Category> roots = new ArrayList<>();

        for (Category category : categories) {
            if (category.getParentId() == null) {
                roots.add(category);
            } else {
                childrenByParent
                        .computeIfAbsent(category.getParentId(), k -> new ArrayList<>())
                        .add(category);
            }
        }

        return roots.stream()
                .map(root -> toNode(root, childrenByParent))
                .toList();
    }

    private CategoryNodeResponse toNode(Category category, Map<UUID, List<Category>> childrenByParent) {
        List<CategoryNodeResponse> childNodes = childrenByParent
                .getOrDefault(category.getId(), List.of())
                .stream()
                .map(child -> toNode(child, childrenByParent))
                .toList();

        return new CategoryNodeResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getPath(),
                category.getSortOrder(),
                childNodes
        );
    }
}
