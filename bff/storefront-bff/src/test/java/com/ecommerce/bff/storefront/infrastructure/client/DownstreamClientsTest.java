package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.domain.exception.DownstreamServiceException;
import com.ecommerce.bff.storefront.infrastructure.client.dto.CartDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.CategoryNodeDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.InventoryAvailabilityDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.OrderDetailDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.PaymentSummaryDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ProductDetailDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ShipmentSummaryDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.UserAddressDto;
import com.ecommerce.bff.storefront.infrastructure.context.BffRequestContext;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DownstreamClientsTest {

    @AfterEach
    void tearDown() {
        MDC.clear();
        BffRequestContext.clear();
    }

    private RestClient.Builder builderWithServer(String baseUrl) {
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestInterceptor(new HeaderPropagationInterceptor());
    }

    @Test
    void catalogClientFetchesTreeAndProductAndMaps404And500() {
        RestClient.Builder builder = builderWithServer("http://localhost:8083");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CatalogClient client = new CatalogClient(builder.build());

        MDC.put(CorrelationIdConstants.MDC_KEY, "corr-cat");

        UUID catId = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8083/api/v1/catalog/categories/tree"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(CorrelationIdConstants.HEADER_NAME, "corr-cat"))
                .andRespond(withSuccess("""
                        {
                          "success": true,
                          "data": [
                            { "id": "%s", "name": "Electronics", "slug": "electronics", "path": "/electronics", "sortOrder": 1, "children": [] }
                          ]
                        }
                        """.formatted(catId), MediaType.APPLICATION_JSON));

        List<CategoryNodeDto> tree = client.getCategoryTree();
        assertThat(tree).hasSize(1);
        assertThat(tree.getFirst().slug()).isEqualTo("electronics");

        server.reset();
        UUID prodId = UUID.randomUUID();
        server.expect(requestTo("http://localhost:8083/api/v1/catalog/products/wireless-mouse"))
                .andRespond(withSuccess("""
                        {
                          "success": true,
                          "data": {
                            "productId": "%s",
                            "slug": "wireless-mouse",
                            "name": "Wireless Mouse",
                            "description": "Ergonomic mouse",
                            "categoryPath": "/electronics",
                            "brandName": "Acme",
                            "minPriceCents": 2999,
                            "maxPriceCents": 3999,
                            "currency": "USD",
                            "primaryImage": "https://cdn.example.com/mouse.png",
                            "inStock": true,
                            "attributes": {},
                            "variants": [],
                            "images": []
                          }
                        }
                        """.formatted(prodId), MediaType.APPLICATION_JSON));

        ProductDetailDto detail = client.getProductBySlug("wireless-mouse");
        assertThat(detail.productId()).isEqualTo(prodId);

        server.reset();
        server.expect(requestTo("http://localhost:8083/api/v1/catalog/products/missing"))
                .andRespond(withResourceNotFound());
        assertThatThrownBy(() -> client.getProductBySlug("missing"))
                .isInstanceOf(ResourceNotFoundException.class);

        server.reset();
        server.expect(requestTo("http://localhost:8083/api/v1/catalog/products/err"))
                .andRespond(withServerError());
        assertThatThrownBy(() -> client.getProductBySlug("err"))
                .isInstanceOf(DownstreamServiceException.class);
    }

    @Test
    void inventoryClientPostsBatchAndDegradesGracefullyOnFailure() {
        RestClient.Builder builder = builderWithServer("http://localhost:8084");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        InventoryClient client = new InventoryClient(builder.build());

        assertThat(client.getBatchAvailabilityOptional(List.of())).contains(Map.of());

        server.expect(requestTo("http://localhost:8084/api/v1/inventory/skus/batch"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"skus\":[\"SKU-1\",\"SKU-2\"]}"))
                .andRespond(withSuccess("""
                        {
                          "success": true,
                          "data": [
                            { "sku": "SKU-1", "availableQty": 10, "reservedQty": 2, "inStock": true },
                            { "sku": "SKU-2", "availableQty": 0, "reservedQty": 0 }
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        Optional<Map<String, InventoryAvailabilityDto>> result =
                client.getBatchAvailabilityOptional(List.of("SKU-1", "SKU-2", "SKU-1"));

        assertThat(result).isPresent();
        assertThat(result.get().get("SKU-1").availableQty()).isEqualTo(10);
        assertThat(result.get().get("SKU-1").isInStock()).isTrue();
        assertThat(result.get().get("SKU-2").isInStock()).isFalse();
        server.verify();

        server.reset();
        server.expect(requestTo("http://localhost:8084/api/v1/inventory/skus/batch"))
                .andRespond(withServerError());
        assertThat(client.getBatchAvailabilityOptional(List.of("SKU-1"))).isEmpty();
    }

    @Test
    void cartAndUserClientsPropagateAuthAndGuestHeadersAndHandleErrors() {
        RestClient.Builder cartBuilder = builderWithServer("http://localhost:8085");
        MockRestServiceServer cartServer = MockRestServiceServer.bindTo(cartBuilder).build();
        CartClient cartClient = new CartClient(cartBuilder.build());

        RestClient.Builder userBuilder = builderWithServer("http://localhost:8082");
        MockRestServiceServer userServer = MockRestServiceServer.bindTo(userBuilder).build();
        UserClient userClient = new UserClient(userBuilder.build());

        MDC.put(CorrelationIdConstants.MDC_KEY, "corr-checkout");
        BffRequestContext.set("Bearer user-jwt", "guest-tok");

        cartServer.expect(requestTo("http://localhost:8085/api/v1/cart"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer user-jwt"))
                .andExpect(header(BffRequestContext.GUEST_TOKEN_HEADER, "guest-tok"))
                .andExpect(header(CorrelationIdConstants.HEADER_NAME, "corr-checkout"))
                .andRespond(withSuccess("""
                        {
                          "success": true,
                          "data": {
                            "ownerId": "u1",
                            "ownerType": "USER",
                            "items": [],
                            "itemCount": 2,
                            "totalQuantity": 5,
                            "subtotalCents": 5000,
                            "currency": "USD"
                          }
                        }
                        """, MediaType.APPLICATION_JSON));

        CartDto cart = cartClient.getCartRequired();
        assertThat(cart.itemCount()).isEqualTo(2);
        assertThat(cart.totalQuantity()).isEqualTo(5);

        cartServer.reset();
        cartServer.expect(requestTo("http://localhost:8085/api/v1/cart"))
                .andRespond(withServerError());
        assertThat(cartClient.getCartOptional()).isEmpty();

        UUID addrId = UUID.randomUUID();
        userServer.expect(requestTo("http://localhost:8082/api/v1/users/me/addresses"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer user-jwt"))
                .andRespond(withSuccess("""
                        {
                          "success": true,
                          "data": [
                            {
                              "id": "%s",
                              "label": "Home",
                              "recipientName": "Ada Lovelace",
                              "line1": "123 Main St",
                              "city": "Austin",
                              "state": "TX",
                              "postalCode": "78701",
                              "country": "US",
                              "default": true
                            }
                          ]
                        }
                        """.formatted(addrId), MediaType.APPLICATION_JSON));

        Optional<List<UserAddressDto>> addresses = userClient.getMyAddressesOptional();
        assertThat(addresses).isPresent();
        assertThat(addresses.get().getFirst().isDefault()).isTrue();

        userServer.reset();
        userServer.expect(requestTo("http://localhost:8082/api/v1/users/me/addresses"))
                .andRespond(withServerError());
        assertThat(userClient.getMyAddressesOptional()).isEmpty();
    }

    @Test
    void orderPaymentAndShippingClientsHandleRequiredAndOptionalResponses() {
        RestClient.Builder orderBuilder = builderWithServer("http://localhost:8086");
        MockRestServiceServer orderServer = MockRestServiceServer.bindTo(orderBuilder).build();
        OrderClient orderClient = new OrderClient(orderBuilder.build());

        RestClient.Builder paymentBuilder = builderWithServer("http://localhost:8087");
        MockRestServiceServer paymentServer = MockRestServiceServer.bindTo(paymentBuilder).build();
        PaymentClient paymentClient = new PaymentClient(paymentBuilder.build());

        RestClient.Builder shippingBuilder = builderWithServer("http://localhost:8089");
        MockRestServiceServer shippingServer = MockRestServiceServer.bindTo(shippingBuilder).build();
        ShippingClient shippingClient = new ShippingClient(shippingBuilder.build());

        UUID orderId = UUID.randomUUID();
        BffRequestContext.set("Bearer order-jwt", null);

        orderServer.expect(requestTo("http://localhost:8086/api/v1/orders/" + orderId))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer order-jwt"))
                .andRespond(withSuccess("""
                        {
                          "success": true,
                          "data": {
                            "orderId": "%s",
                            "orderNumber": "ORD-1001",
                            "status": "CONFIRMED",
                            "subtotalCents": 10000,
                            "taxCents": 800,
                            "shippingCents": 500,
                            "discountCents": 0,
                            "totalCents": 11300,
                            "currency": "USD",
                            "items": []
                          }
                        }
                        """.formatted(orderId), MediaType.APPLICATION_JSON));

        OrderDetailDto order = orderClient.getOrderDetail(orderId);
        assertThat(order.orderNumber()).isEqualTo("ORD-1001");

        orderServer.reset();
        orderServer.expect(requestTo("http://localhost:8086/api/v1/orders/" + orderId))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> orderClient.getOrderDetail(orderId))
                .isInstanceOf(ForbiddenException.class);

        paymentServer.expect(requestTo("http://localhost:8087/api/v1/payments/orders/" + orderId))
                .andRespond(withSuccess("""
                        {
                          "success": true,
                          "data": {
                            "id": "%s",
                            "orderId": "%s",
                            "amountCents": 11300,
                            "currency": "USD",
                            "provider": "MOCK",
                            "status": "SUCCEEDED"
                          }
                        }
                        """.formatted(UUID.randomUUID(), orderId), MediaType.APPLICATION_JSON));
        Optional<PaymentSummaryDto> payment = paymentClient.getPaymentForOrderOptional(orderId);
        assertThat(payment).isPresent();
        assertThat(payment.get().status()).isEqualTo("SUCCEEDED");

        paymentServer.reset();
        paymentServer.expect(requestTo("http://localhost:8087/api/v1/payments/orders/" + orderId))
                .andRespond(withServerError());
        assertThat(paymentClient.getPaymentForOrderOptional(orderId)).isEmpty();

        shippingServer.expect(requestTo("http://localhost:8089/api/v1/shipments/orders/" + orderId))
                .andRespond(withResourceNotFound());
        Optional<ShipmentSummaryDto> shipment = shippingClient.getShipmentForOrderOptional(orderId);
        assertThat(shipment).isEmpty();
    }
}
