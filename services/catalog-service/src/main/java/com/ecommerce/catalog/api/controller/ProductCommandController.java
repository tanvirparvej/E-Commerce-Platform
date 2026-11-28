package com.ecommerce.catalog.api.controller;

import com.ecommerce.catalog.api.dto.CreateProductRequest;
import com.ecommerce.catalog.api.dto.CreateVariantRequest;
import com.ecommerce.catalog.api.dto.ProductWriteResponse;
import com.ecommerce.catalog.api.dto.UpdateProductRequest;
import com.ecommerce.catalog.api.dto.UpdateVariantRequest;
import com.ecommerce.catalog.api.dto.VariantWriteResponse;
import com.ecommerce.catalog.application.command.AddVariantCommand;
import com.ecommerce.catalog.application.command.AddVariantCommandHandler;
import com.ecommerce.catalog.application.command.CreateProductCommand;
import com.ecommerce.catalog.application.command.CreateProductCommandHandler;
import com.ecommerce.catalog.application.command.DeleteProductCommand;
import com.ecommerce.catalog.application.command.DeleteProductCommandHandler;
import com.ecommerce.catalog.application.command.UpdateProductCommand;
import com.ecommerce.catalog.application.command.UpdateProductCommandHandler;
import com.ecommerce.catalog.application.command.UpdateVariantCommand;
import com.ecommerce.catalog.application.command.UpdateVariantCommandHandler;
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
 * Admin CQRS Command controller for managing products and SKU variants.
 */
@RestController
@RequestMapping("/api/v1/admin/products")
@Tag(name = "Admin Product Commands", description = "Write-side endpoints for managing products and variants")
public class ProductCommandController {

    private final CreateProductCommandHandler createProductCommandHandler;
    private final UpdateProductCommandHandler updateProductCommandHandler;
    private final DeleteProductCommandHandler deleteProductCommandHandler;
    private final AddVariantCommandHandler addVariantCommandHandler;
    private final UpdateVariantCommandHandler updateVariantCommandHandler;

    public ProductCommandController(
            CreateProductCommandHandler createProductCommandHandler,
            UpdateProductCommandHandler updateProductCommandHandler,
            DeleteProductCommandHandler deleteProductCommandHandler,
            AddVariantCommandHandler addVariantCommandHandler,
            UpdateVariantCommandHandler updateVariantCommandHandler
    ) {
        this.createProductCommandHandler = createProductCommandHandler;
        this.updateProductCommandHandler = updateProductCommandHandler;
        this.deleteProductCommandHandler = deleteProductCommandHandler;
        this.addVariantCommandHandler = addVariantCommandHandler;
        this.updateVariantCommandHandler = updateVariantCommandHandler;
    }

    @PostMapping
    @Operation(summary = "Create product", description = "Creates a product with variants/images, syncs read projections, and enqueues ProductCreated outbox event")
    public ResponseEntity<ApiResponse<ProductWriteResponse>> createProduct(
            @Valid @RequestBody CreateProductRequest request
    ) {
        ProductWriteResponse response = createProductCommandHandler.handle(new CreateProductCommand(
                request.name(),
                request.slug(),
                request.description(),
                request.categoryId(),
                request.brandId(),
                request.status(),
                request.variants(),
                request.images()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PutMapping("/{productId}")
    @Operation(summary = "Update product", description = "Updates product metadata/images, refreshes projections, evicts Redis cache, and emits ProductUpdated event")
    public ResponseEntity<ApiResponse<ProductWriteResponse>> updateProduct(
            @PathVariable UUID productId,
            @Valid @RequestBody UpdateProductRequest request
    ) {
        ProductWriteResponse response = updateProductCommandHandler.handle(new UpdateProductCommand(
                productId,
                request.name(),
                request.slug(),
                request.description(),
                request.categoryId(),
                request.brandId(),
                request.status(),
                request.images()
        ));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @DeleteMapping("/{productId}")
    @Operation(summary = "Archive product", description = "Archives a product, removes its read projection, evicts Redis cache, and emits ProductUpdated event")
    public ResponseEntity<ApiResponse<Void>> deleteProduct(@PathVariable UUID productId) {
        deleteProductCommandHandler.handle(new DeleteProductCommand(productId));
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @PostMapping("/{productId}/variants")
    @Operation(summary = "Add product variant", description = "Adds a new SKU variant to an existing product and refreshes read projections")
    public ResponseEntity<ApiResponse<VariantWriteResponse>> addVariant(
            @PathVariable UUID productId,
            @Valid @RequestBody CreateVariantRequest request
    ) {
        VariantWriteResponse response = addVariantCommandHandler.handle(new AddVariantCommand(
                productId,
                request.sku(),
                request.title(),
                request.priceCents(),
                request.currency(),
                request.attributes(),
                request.status()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PutMapping("/{productId}/variants/{variantId}")
    @Operation(summary = "Update product variant", description = "Updates SKU variant details/price, refreshes read projections, and emits SkuPriceChanged if price changed")
    public ResponseEntity<ApiResponse<VariantWriteResponse>> updateVariant(
            @PathVariable UUID productId,
            @PathVariable UUID variantId,
            @Valid @RequestBody UpdateVariantRequest request
    ) {
        VariantWriteResponse response = updateVariantCommandHandler.handle(new UpdateVariantCommand(
                productId,
                variantId,
                request.title(),
                request.priceCents(),
                request.currency(),
                request.attributes(),
                request.status()
        ));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
