package com.ecommerce.order.application.projection;

import com.ecommerce.order.domain.model.Order;
import com.ecommerce.order.domain.model.OrderStatus;
import com.ecommerce.order.domain.model.OrderSummaryView;
import com.ecommerce.order.domain.repository.OrderReadRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Maintains the CQRS read-side {@code order_summary_view} projection on order lifecycle changes.
 */
@Component
public class OrderSummaryProjectionUpdater {

    private final OrderReadRepository orderReadRepository;

    public OrderSummaryProjectionUpdater(OrderReadRepository orderReadRepository) {
        this.orderReadRepository = orderReadRepository;
    }

    public void onOrderCreated(Order order, String primaryItemImage) {
        String primaryItemName = order.getItems().isEmpty()
                ? "Order Items"
                : order.getItems().getFirst().getProductName();

        OrderSummaryView view = new OrderSummaryView(
                order.getId(),
                order.getOrderNumber(),
                order.getUserId(),
                order.getStatus(),
                order.getTotalItemQuantity(),
                order.getTotalCents(),
                primaryItemName,
                primaryItemImage,
                null,
                order.getCreatedAt()
        );
        orderReadRepository.save(view);
    }

    public void onStatusUpdated(Order order) {
        orderReadRepository.findById(order.getId()).ifPresent(view -> {
            view.updateStatus(order.getStatus());
            orderReadRepository.save(view);
        });
    }

    public void onTrackingAssigned(UUID orderId, OrderStatus status, String trackingNumber) {
        orderReadRepository.findById(orderId).ifPresent(view -> {
            view.updateStatusAndTracking(status, trackingNumber);
            orderReadRepository.save(view);
        });
    }
}
