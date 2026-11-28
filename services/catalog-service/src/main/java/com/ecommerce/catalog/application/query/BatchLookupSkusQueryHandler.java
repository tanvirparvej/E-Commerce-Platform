package com.ecommerce.catalog.application.query;

import com.ecommerce.catalog.api.dto.SkuSnapshotResponse;
import com.ecommerce.catalog.domain.model.SkuReadView;
import com.ecommerce.catalog.domain.repository.SkuReadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BatchLookupSkusQueryHandler {

    private final SkuReadRepository skuReadRepository;

    public BatchLookupSkusQueryHandler(SkuReadRepository skuReadRepository) {
        this.skuReadRepository = skuReadRepository;
    }

    @Transactional(readOnly = true)
    public List<SkuSnapshotResponse> handle(BatchLookupSkusQuery query) {
        if (query.skus() == null || query.skus().isEmpty()) {
            return List.of();
        }
        List<String> distinctSkus = query.skus().stream()
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
        if (distinctSkus.isEmpty()) {
            return List.of();
        }

        List<SkuReadView> views = skuReadRepository.findBySkuIn(distinctSkus);
        return views.stream()
                .map(v -> new SkuSnapshotResponse(
                        v.getProductId(),
                        v.getVariantId(),
                        v.getSku(),
                        v.getProductName(),
                        v.getSlug(),
                        v.getPriceCents(),
                        v.getCurrency(),
                        v.getImageUrl(),
                        v.isActive()
                ))
                .toList();
    }
}
