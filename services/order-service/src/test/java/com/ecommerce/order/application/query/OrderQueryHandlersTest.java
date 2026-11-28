package com.ecommerce.order.application.query;

import com.ecommerce.common.api.PageResponse;
import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.order.api.dto.OrderDetailResponse;
import com.ecommerce.order.api.dto.OrderSummaryResponse;
import com.ecommerce.order.api.dto.ShippingAddressDto;
import com.ecommerce.order.application.saga.OrderSagaStep;
import com.ecommerce.order.domain.model.Order;
import com.ecommerce.order.domain.model.OrderItem;
import com.ecommerce.order.domain.model.OrderSagaState;
import com.ecommerce.order.domain.model.OrderStatus;
import com.ecommerce.order.domain.model.OrderSummaryView;
import com.ecommerce.order.domain.repository.OrderReadRepository;
import com.ecommerce.order.domain.repository.OrderSagaStateRepository;
import com.ecommerce.order.domain.repository.OrderWriteRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderQueryHandlersTest {

    @Mock
    private OrderReadRepository orderReadRepository;

    @Mock
    private OrderWriteRepository orderWriteRepository;

    @Mock
    private OrderSagaStateRepository sagaStateRepository;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void listUserOrdersReadsFromOrderSummaryView() {
        UUID userId = UUID.randomUUID();
        OrderSummaryView view = new OrderSummaryView(
                UUID.randomUUID(), "ORD-1", userId, OrderStatus.CONFIRMED,
                2, 9900L, "Keyboard", "https://img/kb.png", "TRK-123", Instant.now()
        );
        when(orderReadRepository.findByUserIdOrderByCreatedAtDesc(eq(userId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(view)));

        ListUserOrdersQueryHandler handler = new ListUserOrdersQueryHandler(orderReadRepository);
        PageResponse<OrderSummaryResponse> page = handler.handle(new ListUserOrdersQuery(userId, null, 0, 20));

        assertThat(page.items()).hasSize(1);
        assertThat(page.items().getFirst().orderNumber()).isEqualTo("ORD-1");
        assertThat(page.items().getFirst().trackingNumber()).isEqualTo("TRK-123");
        assertThat(page.totalElements()).isEqualTo(1);
    }

    @Test
    void getOrderDetailCombinesItemsAddressSagaStepAndTrackingWithOwnershipCheck() throws Exception {
        UUID userId = UUID.randomUUID();
        ShippingAddressDto address = new ShippingAddressDto(
                "Alice", "1 Main St", null, "Seattle", "WA", "98101", "US", "555-1212"
        );
        Order order = Order.create(
                UUID.randomUUID(), "ORD-2", userId,
                5000L, 0L, 0L, 0L, "USD", objectMapper.writeValueAsString(address), "idem-q"
        );
        order.addItem(OrderItem.create("SKU-KB", "Keyboard", 5000L, 1));
        order.markInventoryReserved();
        order.markConfirmed();

        OrderSagaState sagaState = new OrderSagaState(order.getId(), OrderSagaStep.FULFILLMENT_PENDING, "{}");
        OrderSummaryView summaryView = new OrderSummaryView(
                order.getId(), order.getOrderNumber(), userId, OrderStatus.CONFIRMED,
                1, 5000L, "Keyboard", null, "TRK-999", Instant.now()
        );

        when(orderWriteRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));
        when(sagaStateRepository.findById(order.getId())).thenReturn(Optional.of(sagaState));
        when(orderReadRepository.findById(order.getId())).thenReturn(Optional.of(summaryView));

        GetOrderDetailQueryHandler handler = new GetOrderDetailQueryHandler(
                orderWriteRepository, orderReadRepository, sagaStateRepository, objectMapper
        );
        OrderDetailResponse detail = handler.handle(new GetOrderDetailQuery(order.getId(), userId, false));

        assertThat(detail.orderId()).isEqualTo(order.getId());
        assertThat(detail.shippingAddress().city()).isEqualTo("Seattle");
        assertThat(detail.sagaStep()).isEqualTo("FULFILLMENT_PENDING");
        assertThat(detail.trackingNumber()).isEqualTo("TRK-999");

        UUID otherUser = UUID.randomUUID();
        assertThatThrownBy(() -> handler.handle(new GetOrderDetailQuery(order.getId(), otherUser, false)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void getOrderDetailThrowsNotFoundWhenMissing() {
        UUID missingId = UUID.randomUUID();
        when(orderWriteRepository.findWithItemsById(missingId)).thenReturn(Optional.empty());

        GetOrderDetailQueryHandler handler = new GetOrderDetailQueryHandler(
                orderWriteRepository, orderReadRepository, sagaStateRepository, objectMapper
        );

        assertThatThrownBy(() -> handler.handle(new GetOrderDetailQuery(missingId, UUID.randomUUID(), false)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void adminListOrdersQueriesSummaryViewWithSpecification() {
        OrderSummaryView view = new OrderSummaryView(
                UUID.randomUUID(), "ORD-ADMIN-1", UUID.randomUUID(), OrderStatus.SHIPPED,
                3, 15000L, "Monitor", null, "TRK-555", Instant.now()
        );
        when(orderReadRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(view)));

        AdminListOrdersQueryHandler handler = new AdminListOrdersQueryHandler(orderReadRepository);
        PageResponse<OrderSummaryResponse> page = handler.handle(
                new AdminListOrdersQuery(OrderStatus.SHIPPED, Instant.now().minusSeconds(3600), Instant.now(), 0, 10)
        );

        assertThat(page.items()).hasSize(1);
        assertThat(page.items().getFirst().status()).isEqualTo(OrderStatus.SHIPPED);
    }
}
