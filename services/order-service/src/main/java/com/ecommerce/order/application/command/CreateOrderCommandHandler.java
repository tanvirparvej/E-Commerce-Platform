package com.ecommerce.order.application.command;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.exception.BusinessRuleException;
import com.ecommerce.common.exception.ConflictException;
import com.ecommerce.order.api.dto.CreateOrderRequest;
import com.ecommerce.order.api.dto.OrderItemRequest;
import com.ecommerce.order.api.dto.OrderResponse;
import com.ecommerce.order.application.projection.OrderSummaryProjectionUpdater;
import com.ecommerce.order.application.saga.OrderSagaOrchestrator;
import com.ecommerce.order.domain.exception.MissingIdempotencyKeyException;
import com.ecommerce.order.domain.model.Order;
import com.ecommerce.order.domain.model.OrderItem;
import com.ecommerce.order.domain.repository.OrderWriteRepository;
import com.ecommerce.order.infrastructure.cache.OrderIdempotencyCache;
import com.ecommerce.order.infrastructure.client.CatalogClient;
import com.ecommerce.order.infrastructure.client.SkuSnapshotResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * CQRS command handler creating an Order with server-side catalog price snapshots,
 * idempotency guarantees (Redis + DB), read projection initialization, and Saga kickoff.
 */
@Service
public class CreateOrderCommandHandler {

    private static final DateTimeFormatter ORDER_DATE_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    private final OrderWriteRepository orderWriteRepository;
    private final CatalogClient catalogClient;
    private final OrderIdempotencyCache idempotencyCache;
    private final OrderSummaryProjectionUpdater projectionUpdater;
    private final OrderSagaOrchestrator sagaOrchestrator;
    private final ObjectMapper objectMapper;

    public CreateOrderCommandHandler(
            OrderWriteRepository orderWriteRepository,
            CatalogClient catalogClient,
            OrderIdempotencyCache idempotencyCache,
            OrderSummaryProjectionUpdater projectionUpdater,
            OrderSagaOrchestrator sagaOrchestrator,
            ObjectMapper objectMapper
    ) {
        this.orderWriteRepository = orderWriteRepository;
        this.catalogClient = catalogClient;
        this.idempotencyCache = idempotencyCache;
        this.projectionUpdater = projectionUpdater;
        this.sagaOrchestrator = sagaOrchestrator;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public OrderResponse handle(CreateOrderCommand command) {
        if (command.idempotencyKey() == null || command.idempotencyKey().isBlank()) {
            throw new MissingIdempotencyKeyException();
        }
        String key = command.idempotencyKey().trim();

        Optional<OrderResponse> cached = idempotencyCache.get(command.userId(), key);
        if (cached.isPresent()) {
            return cached.get();
        }

        Optional<Order> existingOrder = orderWriteRepository.findByIdempotencyKey(key);
        if (existingOrder.isPresent()) {
            Order existing = existingOrder.get();
            if (!existing.getUserId().equals(command.userId())) {
                throw new ConflictException(
                        "DUPLICATE_IDEMPOTENCY_KEY",
                        "Idempotency-Key has already been used by another request"
                );
            }
            OrderResponse response = OrderResponse.from(existing);
            cacheAfterCommit(command.userId(), key, response);
            return response;
        }

        CreateOrderRequest request = command.request();
        Map<String, Integer> skuQuantities = new LinkedHashMap<>();
        for (OrderItemRequest item : request.items()) {
            String normalizedSku = item.sku().trim();
            skuQuantities.merge(normalizedSku, item.quantity(), Integer::sum);
        }

        List<SkuSnapshotResponse> snapshots = catalogClient.fetchSkusBatch(List.copyOf(skuQuantities.keySet()));
        Map<String, SkuSnapshotResponse> snapshotBySku = snapshots.stream()
                .collect(Collectors.toMap(
                        SkuSnapshotResponse::sku,
                        Function.identity(),
                        (first, second) -> first
                ));

        String orderCurrency = resolveInitialCurrency(request.currency(), snapshots);
        long subtotalCents = 0L;
        String primaryItemImage = null;

        UUID orderId = UUID.randomUUID();
        String orderNumber = generateOrderNumber(orderId);
        String shippingAddressJson = serializeAddress(request);

        Order order = Order.create(
                orderId,
                orderNumber,
                command.userId(),
                0L,
                0L,
                0L,
                0L,
                orderCurrency,
                shippingAddressJson,
                key
        );

        for (Map.Entry<String, Integer> entry : skuQuantities.entrySet()) {
            String sku = entry.getKey();
            int quantity = entry.getValue();
            SkuSnapshotResponse snapshot = snapshotBySku.get(sku);
            if (snapshot == null) {
                throw new BusinessRuleException("SKU_NOT_FOUND", "SKU not found in catalog: " + sku);
            }
            if (!snapshot.active()) {
                throw new BusinessRuleException("SKU_INACTIVE", "SKU is inactive and cannot be ordered: " + sku);
            }
            String skuCurrency = snapshot.currency() != null
                    ? snapshot.currency().toUpperCase(Locale.ROOT)
                    : orderCurrency;
            if (!orderCurrency.equals(skuCurrency)) {
                throw new BusinessRuleException(
                        "CURRENCY_MISMATCH",
                        "SKU " + sku + " currency " + skuCurrency + " does not match order currency " + orderCurrency
                );
            }

            if (primaryItemImage == null) {
                primaryItemImage = snapshot.imageUrl();
            }

            OrderItem orderItem = OrderItem.create(
                    snapshot.sku(),
                    snapshot.productName(),
                    snapshot.priceCents(),
                    quantity
            );
            order.addItem(orderItem);
            subtotalCents = Math.addExact(subtotalCents, orderItem.getLineTotalCents());
        }

        Order authoritativeOrder = Order.create(
                orderId,
                orderNumber,
                command.userId(),
                subtotalCents,
                0L,
                0L,
                0L,
                orderCurrency,
                shippingAddressJson,
                key
        );
        for (OrderItem item : order.getItems()) {
            authoritativeOrder.addItem(OrderItem.create(
                    item.getSku(),
                    item.getProductName(),
                    item.getUnitPriceCents(),
                    item.getQuantity()
            ));
        }

        Order saved = orderWriteRepository.save(authoritativeOrder);
        projectionUpdater.onOrderCreated(saved, primaryItemImage);
        sagaOrchestrator.startOrderSaga(saved, CorrelationIdConstants.currentOrGenerate());

        OrderResponse response = OrderResponse.from(saved);
        cacheAfterCommit(command.userId(), key, response);
        return response;
    }

    private String resolveInitialCurrency(String requestedCurrency, List<SkuSnapshotResponse> snapshots) {
        if (requestedCurrency != null && !requestedCurrency.isBlank()) {
            return requestedCurrency.trim().toUpperCase(Locale.ROOT);
        }
        return snapshots.stream()
                .map(SkuSnapshotResponse::currency)
                .filter(c -> c != null && !c.isBlank())
                .map(c -> c.trim().toUpperCase(Locale.ROOT))
                .findFirst()
                .orElse("USD");
    }

    private String generateOrderNumber(UUID orderId) {
        String datePart = LocalDate.now(ZoneOffset.UTC).format(ORDER_DATE_FMT);
        String suffix = orderId.toString().substring(0, 8).toUpperCase(Locale.ROOT);
        return "ORD-" + datePart + "-" + suffix;
    }

    private String serializeAddress(CreateOrderRequest request) {
        try {
            return objectMapper.writeValueAsString(request.shippingAddress());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize shipping address", ex);
        }
    }

    private void cacheAfterCommit(UUID userId, String key, OrderResponse response) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    idempotencyCache.put(userId, key, response);
                }
            });
        } else {
            idempotencyCache.put(userId, key, response);
        }
    }
}
