package com.ecommerce.order.application.query;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.order.api.dto.OrderDetailResponse;
import com.ecommerce.order.api.dto.OrderItemResponse;
import com.ecommerce.order.api.dto.ShippingAddressDto;
import com.ecommerce.order.domain.model.Order;
import com.ecommerce.order.domain.model.OrderSagaState;
import com.ecommerce.order.domain.model.OrderSummaryView;
import com.ecommerce.order.domain.repository.OrderReadRepository;
import com.ecommerce.order.domain.repository.OrderSagaStateRepository;
import com.ecommerce.order.domain.repository.OrderWriteRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * CQRS read-side handler loading full order details including items, address, Saga step, and tracking.
 */
@Service
public class GetOrderDetailQueryHandler {

    private final OrderWriteRepository orderWriteRepository;
    private final OrderReadRepository orderReadRepository;
    private final OrderSagaStateRepository sagaStateRepository;
    private final ObjectMapper objectMapper;

    public GetOrderDetailQueryHandler(
            OrderWriteRepository orderWriteRepository,
            OrderReadRepository orderReadRepository,
            OrderSagaStateRepository sagaStateRepository,
            ObjectMapper objectMapper
    ) {
        this.orderWriteRepository = orderWriteRepository;
        this.orderReadRepository = orderReadRepository;
        this.sagaStateRepository = sagaStateRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public OrderDetailResponse handle(GetOrderDetailQuery query) {
        Order order = orderWriteRepository.findWithItemsById(query.orderId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ORDER_NOT_FOUND",
                        "Order not found: " + query.orderId()
                ));

        if (!query.admin() && !order.getUserId().equals(query.requesterId())) {
            throw new ForbiddenException(
                    "ORDER_ACCESS_DENIED",
                    "You do not have permission to view this order"
            );
        }

        String sagaStep = sagaStateRepository.findById(order.getId())
                .map(OrderSagaState::getCurrentStep)
                .map(Enum::name)
                .orElse(null);

        String trackingNumber = orderReadRepository.findById(order.getId())
                .map(OrderSummaryView::getTrackingNumber)
                .orElse(null);

        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(i -> new OrderItemResponse(
                        i.getSku(),
                        i.getProductName(),
                        i.getUnitPriceCents(),
                        i.getQuantity(),
                        i.getLineTotalCents()
                ))
                .toList();

        return new OrderDetailResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUserId(),
                order.getStatus(),
                order.getSubtotalCents(),
                order.getTaxCents(),
                order.getShippingCents(),
                order.getDiscountCents(),
                order.getTotalCents(),
                order.getCurrency(),
                deserializeAddress(order.getShippingAddressJson()),
                itemResponses,
                order.getFailureReason(),
                sagaStep,
                trackingNumber,
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }

    private ShippingAddressDto deserializeAddress(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, ShippingAddressDto.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize order shipping address", ex);
        }
    }
}
