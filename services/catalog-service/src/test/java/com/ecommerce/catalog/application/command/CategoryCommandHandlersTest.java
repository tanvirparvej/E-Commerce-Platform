package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.CategoryWriteResponse;
import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.exception.CategoryHasChildrenException;
import com.ecommerce.catalog.domain.exception.CategoryNotFoundException;
import com.ecommerce.catalog.domain.exception.DuplicateSlugException;
import com.ecommerce.catalog.domain.exception.InvalidCatalogStateException;
import com.ecommerce.catalog.domain.model.Category;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.model.ProductStatus;
import com.ecommerce.catalog.domain.repository.CategoryWriteRepository;
import com.ecommerce.catalog.domain.repository.OutboxEventWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductWriteRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryCommandHandlersTest {

    @Mock
    private CategoryWriteRepository categoryRepository;
    @Mock
    private ProductWriteRepository productRepository;
    @Mock
    private ProductProjectionUpdater projectionUpdater;
    @Mock
    private OutboxEventWriteRepository outboxRepository;

    private CreateCategoryCommandHandler createHandler;
    private UpdateCategoryCommandHandler updateHandler;
    private DeleteCategoryCommandHandler deleteHandler;

    @BeforeEach
    void setUp() {
        CatalogCommandSupport support = new CatalogCommandSupport(outboxRepository, new ObjectMapper());
        createHandler = new CreateCategoryCommandHandler(categoryRepository, projectionUpdater, support);
        updateHandler = new UpdateCategoryCommandHandler(categoryRepository, productRepository, projectionUpdater, support);
        deleteHandler = new DeleteCategoryCommandHandler(categoryRepository, productRepository, projectionUpdater);
    }

    @Test
    void createRootCategoryBuildsPathAndEvictsTreeCache() {
        when(categoryRepository.existsBySlug("electronics")).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        CategoryWriteResponse response = createHandler.handle(
                new CreateCategoryCommand(" Electronics ", "Electronics", null, "All devices", 1)
        );

        assertThat(response.name()).isEqualTo("Electronics");
        assertThat(response.slug()).isEqualTo("electronics");
        assertThat(response.path()).isEqualTo("/electronics");
        assertThat(response.parentId()).isNull();
        assertThat(response.active()).isTrue();
        verify(projectionUpdater).evictCategoryTree();
    }

    @Test
    void createChildCategoryInheritsParentPath() {
        UUID parentId = UUID.randomUUID();
        Category parent = new Category(parentId, "Electronics", "electronics", "/electronics", null, null, 1);

        when(categoryRepository.existsBySlug("phones")).thenReturn(false);
        when(categoryRepository.findById(parentId)).thenReturn(Optional.of(parent));
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        CategoryWriteResponse response = createHandler.handle(
                new CreateCategoryCommand("Phones", "phones", parentId, null, 2)
        );

        assertThat(response.path()).isEqualTo("/electronics/phones");
        assertThat(response.parentId()).isEqualTo(parentId);
    }

    @Test
    void createCategoryRejectsDuplicateSlugAndMissingParent() {
        when(categoryRepository.existsBySlug("electronics")).thenReturn(true);
        assertThatThrownBy(() -> createHandler.handle(new CreateCategoryCommand("Electronics", "electronics", null, null, 0)))
                .isInstanceOf(DuplicateSlugException.class);

        UUID missingParentId = UUID.randomUUID();
        when(categoryRepository.existsBySlug("phones")).thenReturn(false);
        when(categoryRepository.findById(missingParentId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> createHandler.handle(new CreateCategoryCommand("Phones", "phones", missingParentId, null, 0)))
                .isInstanceOf(CategoryNotFoundException.class);
    }

    @Test
    void updateCategoryCascadesPathChangeToDescendantsAndResyncsProducts() {
        UUID parentId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        Category parent = new Category(parentId, "Audio", "audio", "/audio", null, null, 1);
        Category child = new Category(childId, "Headphones", "headphones", "/audio/headphones", parentId, null, 1);
        Product childProduct = new Product(UUID.randomUUID(), "Studio Cans", "studio-cans", null, childId, null, ProductStatus.ACTIVE);
        Product parentProduct = new Product(UUID.randomUUID(), "DAC", "dac", null, parentId, null, ProductStatus.ACTIVE);

        when(categoryRepository.findById(parentId)).thenReturn(Optional.of(parent));
        when(categoryRepository.existsBySlugAndIdNot("sound", parentId)).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));
        when(categoryRepository.findByPathStartingWith("/audio/")).thenReturn(List.of(child));
        when(productRepository.findByCategoryId(childId)).thenReturn(List.of(childProduct));
        when(productRepository.findByCategoryId(parentId)).thenReturn(List.of(parentProduct));

        CategoryWriteResponse response = updateHandler.handle(
                new UpdateCategoryCommand(parentId, "Sound", "sound", null, "Updated", 3, true)
        );

        assertThat(response.path()).isEqualTo("/sound");
        assertThat(child.getPath()).isEqualTo("/sound/headphones");
        verify(projectionUpdater).syncProduct(childProduct);
        verify(projectionUpdater).syncProduct(parentProduct);
        verify(projectionUpdater).evictCategoryTree();
    }

    @Test
    void updateCategoryRejectsSelfOrDescendantParent() {
        UUID id = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        Category category = new Category(id, "Audio", "audio", "/audio", null, null, 1);
        Category descendant = new Category(childId, "Headphones", "headphones", "/audio/headphones", id, null, 1);

        when(categoryRepository.findById(id)).thenReturn(Optional.of(category));
        when(categoryRepository.existsBySlugAndIdNot("audio", id)).thenReturn(false);

        assertThatThrownBy(() -> updateHandler.handle(new UpdateCategoryCommand(id, "Audio", "audio", id, null, 1, true)))
                .isInstanceOf(InvalidCatalogStateException.class)
                .hasMessageContaining("own parent");

        when(categoryRepository.findById(childId)).thenReturn(Optional.of(descendant));
        assertThatThrownBy(() -> updateHandler.handle(new UpdateCategoryCommand(id, "Audio", "audio", childId, null, 1, true)))
                .isInstanceOf(InvalidCatalogStateException.class)
                .hasMessageContaining("descendant");
    }

    @Test
    void deleteCategoryDeletesLeafAndRejectsNonEmptyCategory() {
        UUID emptyId = UUID.randomUUID();
        Category empty = new Category(emptyId, "Leaf", "leaf", "/leaf", null, null, 0);
        when(categoryRepository.findById(emptyId)).thenReturn(Optional.of(empty));
        when(categoryRepository.existsByParentId(emptyId)).thenReturn(false);
        when(productRepository.existsByCategoryId(emptyId)).thenReturn(false);

        deleteHandler.handle(new DeleteCategoryCommand(emptyId));

        ArgumentCaptor<Category> deletedCaptor = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepository).delete(deletedCaptor.capture());
        assertThat(deletedCaptor.getValue().getId()).isEqualTo(emptyId);
        verify(projectionUpdater).evictCategoryTree();

        UUID parentId = UUID.randomUUID();
        Category parent = new Category(parentId, "Parent", "parent", "/parent", null, null, 0);
        when(categoryRepository.findById(parentId)).thenReturn(Optional.of(parent));
        when(categoryRepository.existsByParentId(parentId)).thenReturn(true);

        assertThatThrownBy(() -> deleteHandler.handle(new DeleteCategoryCommand(parentId)))
                .isInstanceOf(CategoryHasChildrenException.class);
        verify(categoryRepository, never()).delete(parent);
    }
}
