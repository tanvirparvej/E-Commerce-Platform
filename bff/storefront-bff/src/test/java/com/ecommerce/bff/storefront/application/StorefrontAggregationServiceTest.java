package com.ecommerce.bff.storefront.application;

import com.ecommerce.bff.storefront.api.dto.CheckoutSummaryResponse;
import com.ecommerce.bff.storefront.api.dto.OrderDetailBffResponse;
import com.ecommerce.bff.storefront.api.dto.ProductDetailBffResponse;
import com.ecommerce.bff.storefront.api.dto.StorefrontHomeResponse;
import com.ecommerce.bff.storefront.infrastructure.client.CartClient;
import com.ecommerce.bff.storefront.infrastructure.client.CatalogClient;
import com.ecommerce.bff.storefront.infrastructure.client.InventoryClient;
import com.ecommerce.bff.storefront.infrastructure.client.OrderClient;
import com.ecommerce.bff.storefront.infrastructure.client.PaymentClient;
import com.ecommerce.bff.storefront.infrastructure.client.ShippingClient;
import com.ecommerce.bff.storefront.infrastructure.client.UserClient;
import com.ecommerce.bff.storefront.infrastructure.client.dto.CartDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.CartItemDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.CategoryNodeDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.InventoryAvailabilityDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.OrderDetailDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.OrderItemDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.PaymentSummaryDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ProductCardDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ProductDetailDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ShipmentSummaryDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ShippingAddressDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.UserAddressDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.VariantSummaryDto;
import com.ecommerce.bff.storefront.infrastructure.context.BffRequestContext;
import com.ecommerce.bff.storefront.infrastructure.context.ContextPropagatingExecutor;
import com.ecommerce.common.api.PageResponse;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StorefrontAggregationServiceTest {

    @Mock
    private CatalogClient catalogClient;
    @Mock
    private InventoryClient inventoryClient;
    @Mock
    private CartClient cartClient;
    @Mock
    private UserClient userClient;
    @Mock
    private OrderClient orderClient;
    @Mock
    private PaymentClient paymentClient;
    @Mock
    private ShippingClient shippingClient;

    private ContextPropagatingExecutor executor;
    private StorefrontAggregationService service;

    @BeforeEach
    void setUp() {
        executor = new ContextPropagatingExecutor(Executors.newVirtualThreadPerTaskExecutor());
        service = new StorefrontAggregationService(
                catalogClient,
                inventoryClient,
                cartClient,
                userClient,
                orderClient,
                paymentClient,
                shippingClient,
                executor
        );
    }

    @AfterEach
    void tearDown() {
        executor.close();
        MDC.clear();
        BffRequestContext.clear();
    }

    @Test
    void homeAggregatesParallelCallsAndFallsBackGracefullyWhenCartFails() {
        MDC.put(CorrelationIdConstants.MDC_KEY, "corr-home-1");
        BffRequestContext.set("Bearer jwt-home", null);

        AtomicReference<String> mdcInsideCatalogCall = new AtomicReference<>();
        AtomicReference<Boolean> virtualThreadUsed = new AtomicReference<>(false);

        List<CategoryNodeDto> categories = List.of(
                new CategoryNodeDto(UUID.randomUUID(), "Audio", "audio", "/audio", 1, List.of())
        );
        PageResponse<ProductCardDto> featured = new PageResponse<>(
                List.of(new ProductCardDto(UUID.randomUUID(), "headphones", "Headphones", "/audio", "Acme",
                        9900L, 12900L, "USD", "https://cdn/img.png", true)),
                0, 12, 1L, 1, true
        );
        CartDto cart = new CartDto("u1", "USER", List.of(), 2, 3, 25000L, "USD", Instant.now());

        when(catalogClient.getCategoryTree()).thenAnswer(inv -> {
            mdcInsideCatalogCall.set(MDC.get(CorrelationIdConstants.MDC_KEY));
            virtualThreadUsed.set(Thread.currentThread().isVirtual());
            return categories;
        });
        when(catalogClient.getFeaturedProducts(0, 12)).thenReturn(featured);
        when(cartClient.getCartOptional()).thenReturn(Optional.of(cart));

        StorefrontHomeResponse response = service.getHome(true, 12);

        assertThat(virtualThreadUsed.get()).isTrue();
        assertThat(mdcInsideCatalogCall.get()).isEqualTo("corr-home-1");
        assertThat(response.categories()).hasSize(1);
        assertThat(response.featuredProducts()).hasSize(1);
        assertThat(response.cartItemCount()).isEqualTo(2);
        assertThat(response.cartTotalQuantity()).isEqualTo(3);
        assertThat(response.cartAvailable()).isTrue();

        // Cart fails -> graceful fallback to 0
        when(cartClient.getCartOptional()).thenReturn(Optional.empty());
        StorefrontHomeResponse degraded = service.getHome(true, 12);
        assertThat(degraded.cartItemCount()).isZero();
        assertThat(degraded.cartTotalQuantity()).isZero();
        assertThat(degraded.cartAvailable()).isFalse();
    }

    @Test
    void homeSkipsCartCallForAnonymousVisitor() {
        when(catalogClient.getCategoryTree()).thenReturn(List.of());
        when(catalogClient.getFeaturedProducts(anyInt(), anyInt())).thenReturn(
                new PageResponse<>(List.of(), 0, 12, 0, 0, true)
        );

        StorefrontHomeResponse response = service.getHome(false, 12);

        assertThat(response.cartItemCount()).isZero();
        assertThat(response.cartAvailable()).isFalse();
        verifyNoInteractions(cartClient);
    }

    @Test
    void productDetailMergesLiveInventoryAndDegradesGracefullyWhenInventoryDown() {
        UUID productId = UUID.randomUUID();
        VariantSummaryDto v1 = new VariantSummaryDto(UUID.randomUUID(), "SKU-BLK", "Black", 12900L, "USD", Map.of("color", "black"), "ACTIVE");
        VariantSummaryDto v2 = new VariantSummaryDto(UUID.randomUUID(), "SKU-WHT", "White", 12900L, "USD", Map.of("color", "white"), "ACTIVE");
        ProductDetailDto detail = new ProductDetailDto(
                productId, "keyboard", "Mechanical Keyboard", "Tactile", "/peripherals", "KeyCo",
                12900L, 12900L, "USD", "https://cdn/kb.png", true, Map.of(), List.of(v1, v2), List.of()
        );

        when(catalogClient.getProductBySlug("keyboard")).thenReturn(detail);
        when(inventoryClient.getBatchAvailabilityOptional(List.of("SKU-BLK", "SKU-WHT"))).thenReturn(Optional.of(Map.of(
                "SKU-BLK", new InventoryAvailabilityDto("SKU-BLK", 14, 1, true),
                "SKU-WHT", new InventoryAvailabilityDto("SKU-WHT", 0, 0, false)
        )));

        ProductDetailBffResponse enriched = service.getProductDetail("keyboard");

        assertThat(enriched.inventoryAvailable()).isTrue();
        assertThat(enriched.inStock()).isTrue();
        assertThat(enriched.variants()).hasSize(2);
        assertThat(enriched.variants().get(0).inStock()).isTrue();
        assertThat(enriched.variants().get(0).availableQty()).isEqualTo(14);
        assertThat(enriched.variants().get(1).inStock()).isFalse();
        assertThat(enriched.variants().get(1).availableQty()).isZero();

        // Inventory service unavailable -> graceful fallback
        when(inventoryClient.getBatchAvailabilityOptional(anyList())).thenReturn(Optional.empty());
        ProductDetailBffResponse degraded = service.getProductDetail("keyboard");

        assertThat(degraded.inventoryAvailable()).isFalse();
        assertThat(degraded.inStock()).isTrue();
        assertThat(degraded.variants().get(0).availableQty()).isNull();
        assertThat(degraded.variants().get(0).inStock()).isTrue();
    }

    @Test
    void checkoutSummaryDetectsStockWarningsAndSelectsDefaultAddress() {
        CartItemDto item1 = new CartItemDto("SKU-1", UUID.randomUUID(), "Mouse", 3000L, "USD", 2, 6000L, null, Instant.now());
        CartItemDto item2 = new CartItemDto("SKU-2", UUID.randomUUID(), "Pad", 1500L, "USD", 5, 7500L, null, Instant.now());
        CartDto cart = new CartDto("u1", "USER", List.of(item1, item2), 2, 7, 13500L, "USD", Instant.now());

        UserAddressDto secondary = new UserAddressDto(UUID.randomUUID(), "Work", "Ada", "100 Work St", null, "Austin", "TX", "78701", "US", false);
        UserAddressDto primary = new UserAddressDto(UUID.randomUUID(), "Home", "Ada", "200 Home St", null, "Austin", "TX", "78702", "US", true);

        when(cartClient.getCartRequired()).thenReturn(cart);
        when(userClient.getMyAddressesOptional()).thenReturn(Optional.of(List.of(secondary, primary)));
        when(inventoryClient.getBatchAvailabilityOptional(List.of("SKU-1", "SKU-2"))).thenReturn(Optional.of(Map.of(
                "SKU-1", new InventoryAvailabilityDto("SKU-1", 10, 0, true),
                "SKU-2", new InventoryAvailabilityDto("SKU-2", 2, 0, true)
        )));

        CheckoutSummaryResponse summary = service.getCheckoutSummary();

        assertThat(summary.addressesAvailable()).isTrue();
        assertThat(summary.defaultAddress()).isEqualTo(primary);
        assertThat(summary.inventoryAvailable()).isTrue();
        assertThat(summary.hasStockWarnings()).isTrue();
        assertThat(summary.canCheckout()).isFalse();
        assertThat(summary.stockWarnings()).hasSize(1);
        assertThat(summary.stockWarnings().getFirst().sku()).isEqualTo("SKU-2");
        assertThat(summary.stockWarnings().getFirst().requestedQty()).isEqualTo(5);
        assertThat(summary.stockWarnings().getFirst().availableQty()).isEqualTo(2);
    }

    @Test
    void orderDetailAggregatesInParallelAndDegradesWhenPaymentOrShippingUnavailable() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        OrderDetailDto order = new OrderDetailDto(
                orderId, "ORD-2026", userId, "CONFIRMED", 10000L, 800L, 500L, 0L, 11300L, "USD",
                new ShippingAddressDto("Ada", "200 Home St", null, "Austin", "TX", "78702", "US", null),
                List.of(new OrderItemDto("SKU-1", "Mouse", 5000L, 2, 10000L)),
                null, "COMPLETED", "TRK-99", Instant.now(), Instant.now()
        );
        PaymentSummaryDto payment = new PaymentSummaryDto(
                UUID.randomUUID(), orderId, 11300L, "USD", "MOCK", "tx-1", "SUCCEEDED", null, Instant.now(), Instant.now()
        );
        ShipmentSummaryDto shipment = new ShipmentSummaryDto(
                UUID.randomUUID(), orderId, "UPS", "TRK-99", "IN_TRANSIT", Instant.now(), null, List.of()
        );

        when(orderClient.getOrderDetail(orderId)).thenReturn(order);
        when(paymentClient.getPaymentForOrderOptional(orderId)).thenReturn(Optional.of(payment));
        when(shippingClient.getShipmentForOrderOptional(orderId)).thenReturn(Optional.of(shipment));

        OrderDetailBffResponse full = service.getOrderDetail(orderId);
        assertThat(full.orderNumber()).isEqualTo("ORD-2026");
        assertThat(full.paymentAvailable()).isTrue();
        assertThat(full.payment().status()).isEqualTo("SUCCEEDED");
        assertThat(full.shippingAvailable()).isTrue();
        assertThat(full.shipment().trackingNumber()).isEqualTo("TRK-99");

        // Payment and shipping unavailable -> graceful degradation
        when(paymentClient.getPaymentForOrderOptional(orderId)).thenReturn(Optional.empty());
        when(shippingClient.getShipmentForOrderOptional(orderId)).thenReturn(Optional.empty());

        OrderDetailBffResponse degraded = service.getOrderDetail(orderId);
        assertThat(degraded.orderNumber()).isEqualTo("ORD-2026");
        assertThat(degraded.payment()).isNull();
        assertThat(degraded.paymentAvailable()).isFalse();
        assertThat(degraded.shipment()).isNull();
        assertThat(degraded.shippingAvailable()).isFalse();
    }

    @Test
    void orderDetailUnwrapsDomainExceptionsFromCompletableFuture() {
        UUID orderId = UUID.randomUUID();
        when(orderClient.getOrderDetail(orderId))
                .thenThrow(new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found"));
        when(paymentClient.getPaymentForOrderOptional(orderId)).thenReturn(Optional.empty());
        when(shippingClient.getShipmentForOrderOptional(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOrderDetail(orderId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Order not found");
    }
}
