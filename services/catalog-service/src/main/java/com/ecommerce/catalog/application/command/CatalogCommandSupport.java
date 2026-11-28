package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.CategoryWriteResponse;
import com.ecommerce.catalog.api.dto.ProductImageRequest;
import com.ecommerce.catalog.api.dto.ProductWriteResponse;
import com.ecommerce.catalog.api.dto.VariantWriteResponse;
import com.ecommerce.catalog.domain.exception.InvalidCatalogStateException;
import com.ecommerce.catalog.domain.model.Category;
import com.ecommerce.catalog.domain.model.OutboxEvent;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.model.ProductImage;
import com.ecommerce.catalog.domain.model.ProductStatus;
import com.ecommerce.catalog.domain.model.ProductVariant;
import com.ecommerce.catalog.domain.model.VariantStatus;
import com.ecommerce.catalog.domain.repository.OutboxEventWriteRepository;
import com.ecommerce.catalog.infrastructure.messaging.CatalogTopicConstants;
import com.ecommerce.catalog.infrastructure.messaging.event.ProductCreatedPayload;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.event.BaseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Shared command-side helper for outbox serialization, enum validation, and write DTO mapping.
 */
@Component
public class CatalogCommandSupport {

    private final OutboxEventWriteRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public CatalogCommandSupport(OutboxEventWriteRepository outboxRepository, ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    public <T> void enqueueOutboxEvent(String aggregateType, UUID aggregateId, String eventType, T payload) {
        String correlationId = CorrelationIdConstants.currentOrGenerate();
        BaseEvent<T> envelope = BaseEvent.of(eventType, CatalogTopicConstants.SERVICE_NAME, correlationId, payload);
        outboxRepository.save(new OutboxEvent(
                envelope.eventId(),
                aggregateType,
                aggregateId.toString(),
                eventType,
                writeJson(envelope),
                correlationId
        ));
    }

    public String writeJson(Object value) {
        if (value == null) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new InvalidCatalogStateException("SERIALIZATION_ERROR", "Failed to serialize catalog payload");
        }
    }

    public String writeAttributesJson(Map<String, Object> attributes) {
        return attributes == null ? "{}" : writeJson(attributes);
    }

    public ProductStatus parseProductStatus(String status, ProductStatus defaultStatus) {
        if (status == null || status.isBlank()) {
            return defaultStatus;
        }
        try {
            return ProductStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new InvalidCatalogStateException("INVALID_PRODUCT_STATUS", "Unsupported product status: " + status);
        }
    }

    public VariantStatus parseVariantStatus(String status, VariantStatus defaultStatus) {
        if (status == null || status.isBlank()) {
            return defaultStatus;
        }
        try {
            return VariantStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new InvalidCatalogStateException("INVALID_VARIANT_STATUS", "Unsupported variant status: " + status);
        }
    }

    public List<ProductImage> toProductImages(List<ProductImageRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }
        return requests.stream()
                .map(req -> new ProductImage(
                        UUID.randomUUID(),
                        req.url().trim(),
                        req.altText(),
                        req.sortOrder(),
                        req.primary()
                ))
                .toList();
    }

    public String normalizeSlug(String rawSlug) {
        return rawSlug.trim().toLowerCase();
    }

    public List<ProductCreatedPayload.SkuEventSummary> toSkuSummaries(Product product) {
        return product.getVariants().stream()
                .map(v -> new ProductCreatedPayload.SkuEventSummary(
                        v.getId(),
                        v.getSku(),
                        v.getPriceCents(),
                        v.getCurrency()
                ))
                .toList();
    }

    public CategoryWriteResponse toCategoryResponse(Category category) {
        return new CategoryWriteResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getPath(),
                category.getParentId(),
                category.getSortOrder(),
                category.isActive(),
                category.getUpdatedAt()
        );
    }

    public ProductWriteResponse toProductResponse(Product product) {
        return new ProductWriteResponse(
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getCategoryId(),
                product.getBrandId(),
                product.getStatus().name(),
                product.getVariants().stream().map(this::toVariantResponse).toList(),
                product.getUpdatedAt()
        );
    }

    public VariantWriteResponse toVariantResponse(ProductVariant variant) {
        return new VariantWriteResponse(
                variant.getId(),
                variant.getProduct().getId(),
                variant.getSku(),
                variant.getTitle(),
                variant.getPriceCents(),
                variant.getCurrency(),
                variant.getStatus().name()
        );
    }
}
