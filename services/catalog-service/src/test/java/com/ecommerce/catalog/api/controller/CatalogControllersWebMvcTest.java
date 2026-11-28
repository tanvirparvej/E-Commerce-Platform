package com.ecommerce.catalog.api.controller;

import com.ecommerce.catalog.api.dto.BatchSkuLookupRequest;
import com.ecommerce.catalog.api.dto.CategoryNodeResponse;
import com.ecommerce.catalog.api.dto.CategoryWriteResponse;
import com.ecommerce.catalog.api.dto.CreateCategoryRequest;
import com.ecommerce.catalog.api.dto.CreateProductRequest;
import com.ecommerce.catalog.api.dto.CreateVariantRequest;
import com.ecommerce.catalog.api.dto.ProductCardResponse;
import com.ecommerce.catalog.api.dto.ProductDetailResponse;
import com.ecommerce.catalog.api.dto.ProductWriteResponse;
import com.ecommerce.catalog.api.dto.SkuSnapshotResponse;
import com.ecommerce.catalog.api.dto.VariantWriteResponse;
import com.ecommerce.catalog.application.command.AddVariantCommandHandler;
import com.ecommerce.catalog.application.command.CreateCategoryCommandHandler;
import com.ecommerce.catalog.application.command.CreateProductCommandHandler;
import com.ecommerce.catalog.application.command.DeleteCategoryCommandHandler;
import com.ecommerce.catalog.application.command.DeleteProductCommandHandler;
import com.ecommerce.catalog.application.command.UpdateCategoryCommandHandler;
import com.ecommerce.catalog.application.command.UpdateProductCommandHandler;
import com.ecommerce.catalog.application.command.UpdateVariantCommandHandler;
import com.ecommerce.catalog.application.query.BatchLookupSkusQueryHandler;
import com.ecommerce.catalog.application.query.GetCategoryTreeQueryHandler;
import com.ecommerce.catalog.application.query.GetProductBySlugQueryHandler;
import com.ecommerce.catalog.application.query.SearchProductsQueryHandler;
import com.ecommerce.catalog.domain.exception.ProductNotFoundException;
import com.ecommerce.catalog.infrastructure.config.SecurityConfig;
import com.ecommerce.common.api.PageResponse;
import com.ecommerce.common.web.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        CategoryCommandController.class,
        ProductCommandController.class,
        CatalogQueryController.class
})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class CatalogControllersWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtAuthenticationConverter jwtAuthenticationConverter;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private CreateCategoryCommandHandler createCategoryCommandHandler;
    @MockitoBean
    private UpdateCategoryCommandHandler updateCategoryCommandHandler;
    @MockitoBean
    private DeleteCategoryCommandHandler deleteCategoryCommandHandler;
    @MockitoBean
    private CreateProductCommandHandler createProductCommandHandler;
    @MockitoBean
    private UpdateProductCommandHandler updateProductCommandHandler;
    @MockitoBean
    private DeleteProductCommandHandler deleteProductCommandHandler;
    @MockitoBean
    private AddVariantCommandHandler addVariantCommandHandler;
    @MockitoBean
    private UpdateVariantCommandHandler updateVariantCommandHandler;
    @MockitoBean
    private SearchProductsQueryHandler searchProductsQueryHandler;
    @MockitoBean
    private GetProductBySlugQueryHandler getProductBySlugQueryHandler;
    @MockitoBean
    private GetCategoryTreeQueryHandler getCategoryTreeQueryHandler;
    @MockitoBean
    private BatchLookupSkusQueryHandler batchLookupSkusQueryHandler;

    @Test
    void publicCatalogReadAndBatchSkuEndpointsPermitAnonymousAccess() throws Exception {
        UUID productId = UUID.randomUUID();
        when(searchProductsQueryHandler.handle(any())).thenReturn(new PageResponse<>(
                List.of(new ProductCardResponse(productId, "keyboard", "Keyboard", "/electronics", "KeyCo", 9900L, 9900L, "USD", null, true)),
                0, 20, 1, 1, true
        ));
        when(getProductBySlugQueryHandler.handle(any())).thenReturn(new ProductDetailResponse(
                productId, "keyboard", "Keyboard", "Mechanical", "/electronics", "KeyCo",
                9900L, 9900L, "USD", null, true, Map.of(), List.of(), List.of()
        ));
        when(getCategoryTreeQueryHandler.handle(any())).thenReturn(List.of(
                new CategoryNodeResponse(UUID.randomUUID(), "Electronics", "electronics", "/electronics", 1, List.of())
        ));
        when(batchLookupSkusQueryHandler.handle(any())).thenReturn(List.of(
                new SkuSnapshotResponse(productId, UUID.randomUUID(), "KB-01", "Keyboard", "keyboard", 9900L, "USD", null, true)
        ));

        mockMvc.perform(get("/api/v1/catalog/products").param("q", "keyboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].slug").value("keyboard"));

        mockMvc.perform(get("/api/v1/catalog/products/keyboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Keyboard"));

        mockMvc.perform(get("/api/v1/catalog/categories/tree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].slug").value("electronics"));

        mockMvc.perform(post("/api/v1/catalog/skus/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BatchSkuLookupRequest(List.of("KB-01")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].sku").value("KB-01"))
                .andExpect(jsonPath("$.data[0].priceCents").value(9900));
    }

    @Test
    void queryValidationAndNotFoundReturnProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/catalog/skus/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skus\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        when(getProductBySlugQueryHandler.handle(any())).thenThrow(new ProductNotFoundException("unknown-item"));
        mockMvc.perform(get("/api/v1/catalog/products/unknown-item"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PRODUCT_NOT_FOUND"));
    }

    @Test
    void adminEndpointsEnforceAdminOrSellerRolesFromJwtClaims() throws Exception {
        CreateCategoryRequest categoryRequest = new CreateCategoryRequest("Audio", "audio", null, "Sound gear", 1);

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/v1/admin/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(categoryRequest)))
                .andExpect(status().isUnauthorized());

        // Customer role -> 403
        mockMvc.perform(post("/api/v1/admin/categories")
                        .with(jwt()
                                .jwt(j -> j.subject(UUID.randomUUID().toString()).claim("roles", List.of("CUSTOMER")))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(categoryRequest)))
                .andExpect(status().isForbidden());

        UUID categoryId = UUID.randomUUID();
        when(createCategoryCommandHandler.handle(any())).thenReturn(
                new CategoryWriteResponse(categoryId, "Audio", "audio", "/audio", null, 1, true, Instant.now())
        );

        // ADMIN role -> 201 Created
        mockMvc.perform(post("/api/v1/admin/categories")
                        .with(jwt()
                                .jwt(j -> j.subject(UUID.randomUUID().toString()).claim("roles", List.of("ADMIN")))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(categoryRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.slug").value("audio"));

        // SELLER role -> 201 Created on product creation
        UUID productId = UUID.randomUUID();
        UUID variantId = UUID.randomUUID();
        CreateProductRequest productRequest = new CreateProductRequest(
                "Studio Mic", "studio-mic", "USB-C mic", categoryId, null, "ACTIVE",
                List.of(new CreateVariantRequest("MIC-1", "Black", 7900L, "USD", Map.of(), "ACTIVE")),
                List.of()
        );
        when(createProductCommandHandler.handle(any())).thenReturn(new ProductWriteResponse(
                productId, "Studio Mic", "studio-mic", categoryId, null, "ACTIVE",
                List.of(new VariantWriteResponse(variantId, productId, "MIC-1", "Black", 7900L, "USD", "ACTIVE")),
                Instant.now()
        ));

        mockMvc.perform(post("/api/v1/admin/products")
                        .with(jwt()
                                .jwt(j -> j.subject(UUID.randomUUID().toString()).claim("roles", List.of("ROLE_SELLER")))
                                .authorities(new SimpleGrantedAuthority("ROLE_SELLER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.variants[0].sku").value("MIC-1"));

        mockMvc.perform(delete("/api/v1/admin/categories/{id}", categoryId)
                        .with(jwt()
                                .jwt(j -> j.subject(UUID.randomUUID().toString()).claim("roles", List.of("ADMIN")))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(deleteCategoryCommandHandler).handle(any());
    }

    @Test
    void jwtAuthenticationConverterMapsRolesClaimToRoleAuthorities() {
        Jwt jwtToken = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(UUID.randomUUID().toString())
                .claim("roles", List.of("ADMIN", "ROLE_SELLER", " "))
                .build();

        var authentication = jwtAuthenticationConverter.convert(jwtToken);

        assertThat(authentication).isNotNull();
        assertThat(authentication.getAuthorities())
                .extracting("authority")
                .containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_SELLER");
    }

    @Test
    void adminRequestsRejectInvalidPayloadsWith400ValidationProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/admin/categories")
                        .with(jwt()
                                .jwt(j -> j.subject(UUID.randomUUID().toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"slug\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.slug").exists());

        mockMvc.perform(post("/api/v1/admin/products")
                        .with(jwt()
                                .jwt(j -> j.subject(UUID.randomUUID().toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_SELLER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test\",\"slug\":\"test\",\"categoryId\":\"" + UUID.randomUUID() + "\",\"variants\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.variants").exists());
    }
}
