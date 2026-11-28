package com.ecommerce.catalog.application.query;

import com.ecommerce.catalog.api.dto.ProductCardResponse;
import com.ecommerce.catalog.domain.model.ProductReadView;
import com.ecommerce.catalog.domain.repository.ProductReadRepository;
import com.ecommerce.common.api.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SearchProductsQueryHandler {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_PAGE_SIZE = 20;

    private final ProductReadRepository productReadRepository;

    public SearchProductsQueryHandler(ProductReadRepository productReadRepository) {
        this.productReadRepository = productReadRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductCardResponse> handle(SearchProductsQuery query) {
        int page = Math.max(0, query.page());
        int size = query.size() <= 0 ? DEFAULT_PAGE_SIZE : Math.min(query.size(), MAX_PAGE_SIZE);

        Page<ProductReadView> result = productReadRepository.searchProducts(
                query.q(),
                query.category(),
                query.brand(),
                query.minPriceCents(),
                query.maxPriceCents(),
                query.sort(),
                PageRequest.of(page, size)
        );

        List<ProductCardResponse> items = result.getContent().stream()
                .map(view -> new ProductCardResponse(
                        view.getProductId(),
                        view.getSlug(),
                        view.getName(),
                        view.getCategoryPath(),
                        view.getBrandName(),
                        view.getMinPriceCents(),
                        view.getMaxPriceCents(),
                        view.getCurrency(),
                        view.getPrimaryImage(),
                        view.isInStock()
                ))
                .toList();

        return new PageResponse<>(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }
}
