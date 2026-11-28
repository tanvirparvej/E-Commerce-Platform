package com.ecommerce.order.application.command;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.order.api.dto.OrderResponse;
import com.ecommerce.order.application.projection.OrderSummaryProjectionUpdater;
import com.ecommerce.order.application.saga.OrderSagaOrchestrator;
import com.ecommerce.order.domain.model.Order;
import com.ecommerce.order.domain.model.OrderStatus;
import com.ecommerce.order.domain.repository.OrderWriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CQRS command handler cancelling an order if permitted and scheduling Saga compensations.
 */
@Service
public class CancelOrderCommandHandler {

    private final OrderWriteRepository orderWriteRepository;
    private final OrderSummaryProjectionUpdater projectionUpdater;
    private final OrderSagaOrchestrator sagaOrchestrator;

    public CancelOrderCommandHandler(
            OrderWriteRepository orderWriteRepository,
            OrderSummaryProjectionUpdater projectionUpdater,
            OrderSagaOrchestrator sagaOrchestrator
    ) {
        this.orderWriteRepository = orderWriteRepository;
        this.projectionUpdater = projectionUpdater;
        this.sagaOrchestrator = sagaOrchestrator;
    }

    @Transactional
    public OrderResponse handle(CancelOrderCommand command) {
        Order order = orderWriteRepository.findWithItemsById(command.orderId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ORDER_NOT_FOUND",
                        "Order not found: " + command.orderId()
                ));

        if (!command.admin() && !order.getUserId().equals(command.requesterId())) {
            throw new ForbiddenException(
                    "ORDER_ACCESS_DENIED",
                    "You do not have permission to cancel this order"
            );
        }

        OrderStatus previousStatus = order.cancelByUser(command.reason());
        Order saved = orderWriteRepository.save(order);
        projectionUpdater.onStatusUpdated(saved);
        sagaOrchestrator.compensateOnUserCancellation(
                saved,
                previousStatus,
                saved.getFailureReason(),
                CorrelationIdConstants.currentOrGenerate()
        );
        return OrderResponse.from(saved);
    }
}
