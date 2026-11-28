package com.ecommerce.cart.api.controller;

import com.ecommerce.cart.api.dto.AddCartItemRequest;
import com.ecommerce.cart.api.dto.CartItemResponse;
import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.api.dto.UpdateCartItemRequest;
import com.ecommerce.cart.application.command.AddCartItemCommand;
import com.ecommerce.cart.application.command.AddCartItemCommandHandler;
import com.ecommerce.cart.application.command.ClearCartCommand;
import com.ecommerce.cart.application.command.ClearCartCommandHandler;
import com.ecommerce.cart.application.command.MergeCartCommand;
import com.ecommerce.cart.application.command.MergeCartCommandHandler;
import com.ecommerce.cart.application.command.RemoveCartItemCommand;
import com.ecommerce.cart.application.command.RemoveCartItemCommandHandler;
import com.ecommerce.cart.application.command.UpdateCartItemCommand;
import com.ecommerce.cart.application.command.UpdateCartItemCommandHandler;
import com.ecommerce.cart.application.query.GetCartQuery;
import com.ecommerce.cart.application.query.GetCartQueryHandler;
import com.ecommerce.cart.domain.exception.CartItemNotFoundException;
import com.ecommerce.cart.domain.exception.CatalogServiceUnavailableException;
import com.ecommerce.cart.domain.exception.InactiveSkuException;
import com.ecommerce.cart.domain.exception.SkuNotFoundException;
import com.ecommerce.cart.domain.model.CartOwner;
import com.ecommerce.cart.infrastructure.config.SecurityConfig;
import com.ecommerce.common.web.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {CartCommandController.class, CartQueryController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class CartControllersWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private GetCartQueryHandler getCartQueryHandler;

    @MockitoBean
    private AddCartItemCommandHandler addCartItemCommandHandler;

    @MockitoBean
    private UpdateCartItemCommandHandler updateCartItemCommandHandler;

    @MockitoBean
    private RemoveCartItemCommandHandler removeCartItemCommandHandler;

    @MockitoBean
    private ClearCartCommandHandler clearCartCommandHandler;

    @MockitoBean
    private MergeCartCommandHandler mergeCartCommandHandler;

    private static final UUID USER_ID = UUID.randomUUID();
    private static final String GUEST_TOKEN = "guest-token-xyz";

    private CartResponse sampleCart(String ownerId, String ownerType, int qty) {
        CartItemResponse item = new CartItemResponse(
                "SKU-1",
                UUID.randomUUID(),
                "Studio Headphones",
                15000L,
                "USD",
                qty,
                15000L * qty,
                "https://cdn.example.com/hp.png",
                Instant.now()
        );
        return new CartResponse(ownerId, ownerType, List.of(item), 1, qty, 15000L * qty, "USD", Instant.now());
    }

    @Test
    void getCartSupportsGuestTokenAndAuthenticatedJwtAndRejectsMissingIdentity() throws Exception {
        when(getCartQueryHandler.handle(new GetCartQuery(CartOwner.guest(GUEST_TOKEN))))
                .thenReturn(sampleCart(GUEST_TOKEN, "GUEST", 1));
        when(getCartQueryHandler.handle(new GetCartQuery(CartOwner.user(USER_ID))))
                .thenReturn(sampleCart(USER_ID.toString(), "USER", 2));

        mockMvc.perform(get("/api/v1/cart")
                        .header("X-Guest-Token", GUEST_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.ownerType").value("GUEST"))
                .andExpect(jsonPath("$.data.ownerId").value(GUEST_TOKEN));

        mockMvc.perform(get("/api/v1/cart")
                        .with(jwt()
                                .jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.ownerType").value("USER"))
                .andExpect(jsonPath("$.data.totalQuantity").value(2));

        mockMvc.perform(get("/api/v1/cart"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("CART_IDENTITY_REQUIRED"));
    }

    @Test
    void addItemValidatesRequestAndMapsCatalogErrors() throws Exception {
        when(addCartItemCommandHandler.handle(new AddCartItemCommand(CartOwner.guest(GUEST_TOKEN), "SKU-1", 2)))
                .thenReturn(sampleCart(GUEST_TOKEN, "GUEST", 2));

        mockMvc.perform(post("/api/v1/cart/items")
                        .header("X-Guest-Token", GUEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddCartItemRequest("SKU-1", 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalQuantity").value(2))
                .andExpect(jsonPath("$.data.subtotalCents").value(30000));

        mockMvc.perform(post("/api/v1/cart/items")
                        .header("X-Guest-Token", GUEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"\",\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.sku").exists())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());

        doThrow(new InactiveSkuException("SKU-OFF")).when(addCartItemCommandHandler).handle(any());
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("X-Guest-Token", GUEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"SKU-OFF\",\"quantity\":1}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("SKU_INACTIVE"));

        doThrow(new SkuNotFoundException("SKU-404")).when(addCartItemCommandHandler).handle(any());
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("X-Guest-Token", GUEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"SKU-404\",\"quantity\":1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("SKU_NOT_FOUND"));

        doThrow(new CatalogServiceUnavailableException("down")).when(addCartItemCommandHandler).handle(any());
        mockMvc.perform(post("/api/v1/cart/items")
                        .header("X-Guest-Token", GUEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"SKU-1\",\"quantity\":1}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("CATALOG_SERVICE_UNAVAILABLE"));
    }

    @Test
    void updateRemoveAndClearCartEndpointsReturnApiResponse() throws Exception {
        when(updateCartItemCommandHandler.handle(new UpdateCartItemCommand(CartOwner.user(USER_ID), "SKU-1", 5)))
                .thenReturn(sampleCart(USER_ID.toString(), "USER", 5));

        mockMvc.perform(put("/api/v1/cart/items/{sku}", "SKU-1")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateCartItemRequest(5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalQuantity").value(5));

        when(updateCartItemCommandHandler.handle(new UpdateCartItemCommand(CartOwner.user(USER_ID), "MISSING", 1)))
                .thenThrow(new CartItemNotFoundException("MISSING"));
        mockMvc.perform(put("/api/v1/cart/items/{sku}", "MISSING")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CART_ITEM_NOT_FOUND"));

        CartResponse emptyGuest = new CartResponse(GUEST_TOKEN, "GUEST", List.of(), 0, 0, 0L, "USD", Instant.now());
        when(removeCartItemCommandHandler.handle(new RemoveCartItemCommand(CartOwner.guest(GUEST_TOKEN), "SKU-1")))
                .thenReturn(emptyGuest);

        mockMvc.perform(delete("/api/v1/cart/items/{sku}", "SKU-1")
                        .header("X-Guest-Token", GUEST_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.itemCount").value(0));

        CartResponse emptyUser = new CartResponse(USER_ID.toString(), "USER", List.of(), 0, 0, 0L, "USD", Instant.now());
        when(clearCartCommandHandler.handle(new ClearCartCommand(CartOwner.user(USER_ID))))
                .thenReturn(emptyUser);

        mockMvc.perform(delete("/api/v1/cart")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items").isEmpty());
    }

    @Test
    void mergeRequiresJwtAndGuestTokenHeader() throws Exception {
        mockMvc.perform(post("/api/v1/cart/merge")
                        .header("X-Guest-Token", GUEST_TOKEN))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/cart/merge")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MISSING_GUEST_TOKEN"));

        verifyNoInteractions(mergeCartCommandHandler);

        when(mergeCartCommandHandler.handle(new MergeCartCommand(USER_ID, GUEST_TOKEN)))
                .thenReturn(sampleCart(USER_ID.toString(), "USER", 3));

        mockMvc.perform(post("/api/v1/cart/merge")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString())))
                        .header("X-Guest-Token", "  " + GUEST_TOKEN + "  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.ownerId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.data.totalQuantity").value(3));

        verify(mergeCartCommandHandler).handle(new MergeCartCommand(USER_ID, GUEST_TOKEN));
    }
}
