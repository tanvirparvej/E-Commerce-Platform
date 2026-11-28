package com.ecommerce.order.application.query;

import com.ecommerce.common.api.PageResponse;
import com.ecommerce.order.api.dto.OrderSummaryResponse;
import com.ecommerce.order.domain.model.OrderSummaryView;
import com.ecommerce.order.domain.repository.OrderReadRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CQRS read-side handler returning paginated user order summaries from {@code order_summary_view}.
 */
@Service
public class ListUserOrdersQueryHandler {

    private final OrderReadRepository orderReadRepository;

    public ListUserOrdersQueryHandler(OrderReadRepository orderReadRepository) {
        this.orderReadRepository = orderReadRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> handle(ListUserOrdersQuery query) {
        int safePage = Math.max(0, query.page());
        int safeSize = Math.min(Math.max(1, query.size()), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        Page<OrderSummaryView> page = (query.status() == null)
                ? orderReadRepository.findByUserIdOrderByCreatedAtDesc(query.userId(), pageable)
                : orderReadRepository.findByUserIdAndStatusOrderByCreatedAtDesc(query.userId(), query.status(), pageable);

        return new PageResponse<>(
                page.getContent().stream().map(OrderSummaryResponse::from).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }
}
