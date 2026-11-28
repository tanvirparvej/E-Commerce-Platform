package com.ecommerce.order.application.query;

import com.ecommerce.common.api.PageResponse;
import com.ecommerce.order.api.dto.OrderSummaryResponse;
import com.ecommerce.order.domain.model.OrderSummaryView;
import com.ecommerce.order.domain.repository.OrderReadRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin CQRS read-side handler querying {@code order_summary_view} with status and date filters.
 */
@Service
public class AdminListOrdersQueryHandler {

    private final OrderReadRepository orderReadRepository;

    public AdminListOrdersQueryHandler(OrderReadRepository orderReadRepository) {
        this.orderReadRepository = orderReadRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> handle(AdminListOrdersQuery query) {
        int safePage = Math.max(0, query.page());
        int safeSize = Math.min(Math.max(1, query.size()), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Specification<OrderSummaryView> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query.status() != null) {
                predicates.add(cb.equal(root.get("status"), query.status()));
            }
            if (query.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), query.from()));
            }
            if (query.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), query.to()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<OrderSummaryView> page = orderReadRepository.findAll(spec, pageable);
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
