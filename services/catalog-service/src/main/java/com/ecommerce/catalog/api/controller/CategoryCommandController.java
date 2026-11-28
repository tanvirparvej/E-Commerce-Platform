package com.ecommerce.catalog.api.controller;

import com.ecommerce.catalog.api.dto.CategoryWriteResponse;
import com.ecommerce.catalog.api.dto.CreateCategoryRequest;
import com.ecommerce.catalog.api.dto.UpdateCategoryRequest;
import com.ecommerce.catalog.application.command.CreateCategoryCommand;
import com.ecommerce.catalog.application.command.CreateCategoryCommandHandler;
import com.ecommerce.catalog.application.command.DeleteCategoryCommand;
import com.ecommerce.catalog.application.command.DeleteCategoryCommandHandler;
import com.ecommerce.catalog.application.command.UpdateCategoryCommand;
import com.ecommerce.catalog.application.command.UpdateCategoryCommandHandler;
import com.ecommerce.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Admin CQRS Command controller for creating, updating, and deleting catalog categories.
 */
@RestController
@RequestMapping("/api/v1/admin/categories")
@Tag(name = "Admin Category Commands", description = "Write-side endpoints for managing catalog categories")
public class CategoryCommandController {

    private final CreateCategoryCommandHandler createCategoryCommandHandler;
    private final UpdateCategoryCommandHandler updateCategoryCommandHandler;
    private final DeleteCategoryCommandHandler deleteCategoryCommandHandler;

    public CategoryCommandController(
            CreateCategoryCommandHandler createCategoryCommandHandler,
            UpdateCategoryCommandHandler updateCategoryCommandHandler,
            DeleteCategoryCommandHandler deleteCategoryCommandHandler
    ) {
        this.createCategoryCommandHandler = createCategoryCommandHandler;
        this.updateCategoryCommandHandler = updateCategoryCommandHandler;
        this.deleteCategoryCommandHandler = deleteCategoryCommandHandler;
    }

    @PostMapping
    @Operation(summary = "Create category", description = "Creates a new catalog category and evicts the cached category tree")
    public ResponseEntity<ApiResponse<CategoryWriteResponse>> createCategory(
            @Valid @RequestBody CreateCategoryRequest request
    ) {
        CategoryWriteResponse response = createCategoryCommandHandler.handle(new CreateCategoryCommand(
                request.name(),
                request.slug(),
                request.parentId(),
                request.description(),
                request.sortOrder() != null ? request.sortOrder() : 0
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PutMapping("/{categoryId}")
    @Operation(summary = "Update category", description = "Updates a category, cascades materialized path changes, and evicts cache")
    public ResponseEntity<ApiResponse<CategoryWriteResponse>> updateCategory(
            @PathVariable UUID categoryId,
            @Valid @RequestBody UpdateCategoryRequest request
    ) {
        CategoryWriteResponse response = updateCategoryCommandHandler.handle(new UpdateCategoryCommand(
                categoryId,
                request.name(),
                request.slug(),
                request.parentId(),
                request.description(),
                request.sortOrder() != null ? request.sortOrder() : 0,
                request.active() != null ? request.active() : true
        ));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @DeleteMapping("/{categoryId}")
    @Operation(summary = "Delete category", description = "Deletes an empty category without child categories or products")
    public ResponseEntity<ApiResponse<Void>> deleteCategory(@PathVariable UUID categoryId) {
        deleteCategoryCommandHandler.handle(new DeleteCategoryCommand(categoryId));
        return ResponseEntity.ok(ApiResponse.ok(null));
    }
}
