package com.ecommerce.bff.storefront.application;

import com.ecommerce.bff.storefront.api.dto.CheckoutItemResponse;
import com.ecommerce.bff.storefront.api.dto.CheckoutSummaryResponse;
import com.ecommerce.bff.storefront.api.dto.OrderDetailBffResponse;
import com.ecommerce.bff.storefront.api.dto.ProductDetailBffResponse;
import com.ecommerce.bff.storefront.api.dto.StockWarningResponse;
import com.ecommerce.bff.storefront.api.dto.StorefrontHomeResponse;
import com.ecommerce.bff.storefront.api.dto.VariantStockResponse;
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
import com.ecommerce.bff.storefront.infrastructure.client.dto.PaymentSummaryDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ProductCardDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ProductDetailDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ShipmentSummaryDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.UserAddressDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.VariantSummaryDto;
import com.ecommerce.common.api.PageResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;

/**
 * Orchestrates parallel downstream read calls on Java 21 Virtual Threads with graceful degradation.
 */
@Service
public class StorefrontAggregationService {

    private final CatalogClient catalogClient;
    private final InventoryClient inventoryClient;
    private final CartClient cartClient;
    private final UserClient userClient;
    private final OrderClient orderClient;
    private final PaymentClient paymentClient;
    private final ShippingClient shippingClient;
    private final Executor virtualThreadExecutor;

    public StorefrontAggregationService(
            CatalogClient catalogClient,
            InventoryClient inventoryClient,
            CartClient cartClient,
            UserClient userClient,
            OrderClient orderClient,
            PaymentClient paymentClient,
            ShippingClient shippingClient,
            @Qualifier("virtualThreadExecutor") Executor virtualThreadExecutor
    ) {
        this.catalogClient = catalogClient;
        this.inventoryClient = inventoryClient;
        this.cartClient = cartClient;
        this.userClient = userClient;
        this.orderClient = orderClient;
        this.paymentClient = paymentClient;
        this.shippingClient = shippingClient;
        this.virtualThreadExecutor = virtualThreadExecutor;
    }

    public StorefrontHomeResponse getHome(boolean hasIdentity, int featuredSize) {
        int clampedSize = Math.max(1, Math.min(featuredSize, 50));

        CompletableFuture<List<CategoryNodeDto>> categoriesFuture = CompletableFuture.supplyAsync(
                catalogClient::getCategoryTree, virtualThreadExecutor);
        CompletableFuture<PageResponse<ProductCardDto>> featuredFuture = CompletableFuture.supplyAsync(
                () -> catalogClient.getFeaturedProducts(0, clampedSize), virtualThreadExecutor);
        CompletableFuture<Optional<CartDto>> cartFuture = hasIdentity
                ? CompletableFuture.supplyAsync(cartClient::getCartOptional, virtualThreadExecutor)
                : CompletableFuture.completedFuture(Optional.empty());

        List<CategoryNodeDto> categories = await(categoriesFuture);
        PageResponse<ProductCardDto> featuredPage = await(featuredFuture);
        Optional<CartDto> cartOpt = await(cartFuture);

        List<ProductCardDto> featuredProducts = featuredPage != null && featuredPage.items() != null
                ? featuredPage.items()
                : List.of();

        int cartItemCount = cartOpt.map(CartDto::itemCount).orElse(0);
        int cartTotalQuantity = cartOpt.map(CartDto::totalQuantity).orElse(0);
        boolean cartAvailable = hasIdentity && cartOpt.isPresent();

        return new StorefrontHomeResponse(
                categories != null ? categories : List.of(),
                featuredProducts,
                cartItemCount,
                cartTotalQuantity,
                cartAvailable
        );
    }

    public ProductDetailBffResponse getProductDetail(String slug) {
        CompletableFuture<ProductDetailDto> productFuture = CompletableFuture.supplyAsync(
                () -> catalogClient.getProductBySlug(slug), virtualThreadExecutor);
        ProductDetailDto product = await(productFuture);

        List<VariantSummaryDto> rawVariants = product.variants() != null ? product.variants() : List.of();
        List<String> skus = rawVariants.stream()
                .map(VariantSummaryDto::sku)
                .filter(sku -> sku != null && !sku.isBlank())
                .distinct()
                .toList();

        CompletableFuture<Optional<Map<String, InventoryAvailabilityDto>>> inventoryFuture = skus.isEmpty()
                ? CompletableFuture.completedFuture(Optional.of(Map.of()))
                : CompletableFuture.supplyAsync(
                        () -> inventoryClient.getBatchAvailabilityOptional(skus), virtualThreadExecutor);

        Optional<Map<String, InventoryAvailabilityDto>> inventoryOpt = await(inventoryFuture);
        boolean inventoryAvailable = inventoryOpt.isPresent();
        Map<String, InventoryAvailabilityDto> stockMap = inventoryOpt.orElse(Map.of());

        List<VariantStockResponse> variants = rawVariants.stream()
                .map(variant -> toVariantStock(variant, stockMap, inventoryAvailable, product.inStock()))
                .toList();

        boolean overallInStock;
        if (inventoryAvailable && !variants.isEmpty()) {
            overallInStock = variants.stream().anyMatch(VariantStockResponse::inStock);
        } else {
            overallInStock = product.inStock();
        }

        return new ProductDetailBffResponse(
                product.productId(),
                product.slug(),
                product.name(),
                product.description(),
                product.categoryPath(),
                product.brandName(),
                product.minPriceCents(),
                product.maxPriceCents(),
                product.currency(),
                product.primaryImage(),
                overallInStock,
                inventoryAvailable,
                product.attributes() != null ? product.attributes() : Map.of(),
                variants,
                product.images() != null ? product.images() : List.of()
        );
    }

    public CheckoutSummaryResponse getCheckoutSummary() {
        CompletableFuture<Optional<List<UserAddressDto>>> addressesFuture = CompletableFuture.supplyAsync(
                userClient::getMyAddressesOptional, virtualThreadExecutor);
        CompletableFuture<CartDto> cartFuture = CompletableFuture.supplyAsync(
                cartClient::getCartRequired, virtualThreadExecutor);

        CompletableFuture<Optional<Map<String, InventoryAvailabilityDto>>> inventoryFuture =
                cartFuture.thenComposeAsync(cart -> {
                    List<String> skus = extractCartSkus(cart);
                    if (skus.isEmpty()) {
                        return CompletableFuture.completedFuture(Optional.of(Map.of()));
                    }
                    return CompletableFuture.supplyAsync(
                            () -> inventoryClient.getBatchAvailabilityOptional(skus), virtualThreadExecutor);
                }, virtualThreadExecutor);

        CartDto cart = await(cartFuture);
        Optional<List<UserAddressDto>> addressesOpt = await(addressesFuture);
        Optional<Map<String, InventoryAvailabilityDto>> inventoryOpt = await(inventoryFuture);

        boolean addressesAvailable = addressesOpt.isPresent();
        List<UserAddressDto> addresses = addressesOpt.orElse(List.of());
        UserAddressDto defaultAddress = addresses.stream()
                .filter(UserAddressDto::isDefault)
                .findFirst()
                .orElse(addresses.isEmpty() ? null : addresses.getFirst());

        boolean inventoryAvailable = inventoryOpt.isPresent();
        Map<String, InventoryAvailabilityDto> stockMap = inventoryOpt.orElse(Map.of());

        List<CartItemDto> rawItems = cart.items() != null ? cart.items() : List.of();
        List<CheckoutItemResponse> checkoutItems = new ArrayList<>(rawItems.size());
        List<StockWarningResponse> stockWarnings = new ArrayList<>();

        for (CartItemDto item : rawItems) {
            if (inventoryAvailable) {
                InventoryAvailabilityDto availability = stockMap.get(item.sku());
                int availableQty = availability != null ? availability.availableQty() : 0;
                boolean inStock = availability != null && availability.isInStock();

                checkoutItems.add(new CheckoutItemResponse(
                        item.sku(),
                        item.productId(),
                        item.productName(),
                        item.unitPriceCents(),
                        item.currency(),
                        item.quantity(),
                        item.lineTotalCents(),
                        item.imageUrl(),
                        inStock,
                        availableQty
                ));

                if (item.quantity() > availableQty) {
                    stockWarnings.add(new StockWarningResponse(
                            item.sku(),
                            item.productName(),
                            item.quantity(),
                            availableQty,
                            "Requested quantity (" + item.quantity() + ") exceeds available stock (" + availableQty + ") for SKU " + item.sku()
                    ));
                }
            } else {
                checkoutItems.add(new CheckoutItemResponse(
                        item.sku(),
                        item.productId(),
                        item.productName(),
                        item.unitPriceCents(),
                        item.currency(),
                        item.quantity(),
                        item.lineTotalCents(),
                        item.imageUrl(),
                        true,
                        null
                ));
            }
        }

        boolean hasStockWarnings = !stockWarnings.isEmpty();
        boolean canCheckout = !checkoutItems.isEmpty() && !hasStockWarnings;

        return new CheckoutSummaryResponse(
                checkoutItems,
                cart.itemCount(),
                cart.totalQuantity(),
                cart.subtotalCents(),
                cart.currency(),
                addresses,
                defaultAddress,
                addressesAvailable,
                inventoryAvailable,
                hasStockWarnings,
                stockWarnings,
                canCheckout
        );
    }

    public OrderDetailBffResponse getOrderDetail(UUID orderId) {
        CompletableFuture<OrderDetailDto> orderFuture = CompletableFuture.supplyAsync(
                () -> orderClient.getOrderDetail(orderId), virtualThreadExecutor);
        CompletableFuture<Optional<PaymentSummaryDto>> paymentFuture = CompletableFuture.supplyAsync(
                () -> paymentClient.getPaymentForOrderOptional(orderId), virtualThreadExecutor);
        CompletableFuture<Optional<ShipmentSummaryDto>> shipmentFuture = CompletableFuture.supplyAsync(
                () -> shippingClient.getShipmentForOrderOptional(orderId), virtualThreadExecutor);

        OrderDetailDto order = await(orderFuture);
        Optional<PaymentSummaryDto> paymentOpt = await(paymentFuture);
        Optional<ShipmentSummaryDto> shipmentOpt = await(shipmentFuture);

        return new OrderDetailBffResponse(
                order.orderId(),
                order.orderNumber(),
                order.userId(),
                order.status(),
                order.subtotalCents(),
                order.taxCents(),
                order.shippingCents(),
                order.discountCents(),
                order.totalCents(),
                order.currency(),
                order.shippingAddress(),
                order.items() != null ? order.items() : List.of(),
                order.failureReason(),
                order.sagaStep(),
                order.trackingNumber(),
                order.createdAt(),
                order.updatedAt(),
                paymentOpt.orElse(null),
                paymentOpt.isPresent(),
                shipmentOpt.orElse(null),
                shipmentOpt.isPresent()
        );
    }

    private static VariantStockResponse toVariantStock(
            VariantSummaryDto variant,
            Map<String, InventoryAvailabilityDto> stockMap,
            boolean inventoryAvailable,
            boolean catalogInStock
    ) {
        if (!inventoryAvailable) {
            return new VariantStockResponse(
                    variant.variantId(),
                    variant.sku(),
                    variant.title(),
                    variant.priceCents(),
                    variant.currency(),
                    variant.attributes() != null ? variant.attributes() : Map.of(),
                    variant.status(),
                    catalogInStock,
                    null
            );
        }

        InventoryAvailabilityDto availability = stockMap.get(variant.sku());
        int availableQty = availability != null ? availability.availableQty() : 0;
        boolean inStock = availability != null && availability.isInStock();

        return new VariantStockResponse(
                variant.variantId(),
                variant.sku(),
                variant.title(),
                variant.priceCents(),
                variant.currency(),
                variant.attributes() != null ? variant.attributes() : Map.of(),
                variant.status(),
                inStock,
                availableQty
        );
    }

    private static List<String> extractCartSkus(CartDto cart) {
        if (cart == null || cart.items() == null) {
            return List.of();
        }
        return cart.items().stream()
                .map(CartItemDto::sku)
                .filter(sku -> sku != null && !sku.isBlank())
                .distinct()
                .toList();
    }

    private static <T> T await(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException ex) {
            Throwable cause = unwrap(ex);
            if (cause instanceof RuntimeException runtimeEx) {
                throw runtimeEx;
            }
            throw new IllegalStateException("Unexpected error during parallel aggregation", cause);
        }
    }

    private static Throwable unwrap(Throwable ex) {
        Throwable current = ex;
        while ((current instanceof CompletionException || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }
}
