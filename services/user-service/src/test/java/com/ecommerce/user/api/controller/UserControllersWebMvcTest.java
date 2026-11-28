package com.ecommerce.user.api.controller;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.common.web.GlobalExceptionHandler;
import com.ecommerce.user.api.dto.AddressRequest;
import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.api.dto.UpdateProfileRequest;
import com.ecommerce.user.api.dto.UserProfileResponse;
import com.ecommerce.user.application.command.AddAddressCommand;
import com.ecommerce.user.application.command.AddAddressCommandHandler;
import com.ecommerce.user.application.command.DeleteAddressCommand;
import com.ecommerce.user.application.command.DeleteAddressCommandHandler;
import com.ecommerce.user.application.command.UpdateAddressCommand;
import com.ecommerce.user.application.command.UpdateAddressCommandHandler;
import com.ecommerce.user.application.command.UpdateProfileCommand;
import com.ecommerce.user.application.command.UpdateProfileCommandHandler;
import com.ecommerce.user.application.query.GetInternalUserAddressQuery;
import com.ecommerce.user.application.query.GetInternalUserAddressQueryHandler;
import com.ecommerce.user.application.query.GetMyProfileQuery;
import com.ecommerce.user.application.query.GetMyProfileQueryHandler;
import com.ecommerce.user.application.query.ListMyAddressesQuery;
import com.ecommerce.user.application.query.ListMyAddressesQueryHandler;
import com.ecommerce.user.infrastructure.config.SecurityConfig;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        UserProfileCommandController.class,
        UserProfileQueryController.class,
        InternalUserQueryController.class
})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class UserControllersWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private UpdateProfileCommandHandler updateProfileCommandHandler;

    @MockitoBean
    private AddAddressCommandHandler addAddressCommandHandler;

    @MockitoBean
    private UpdateAddressCommandHandler updateAddressCommandHandler;

    @MockitoBean
    private DeleteAddressCommandHandler deleteAddressCommandHandler;

    @MockitoBean
    private GetMyProfileQueryHandler getMyProfileQueryHandler;

    @MockitoBean
    private ListMyAddressesQueryHandler listMyAddressesQueryHandler;

    @MockitoBean
    private GetInternalUserAddressQueryHandler getInternalUserAddressQueryHandler;

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID ADDRESS_ID = UUID.randomUUID();

    @Test
    void endpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/users/me/addresses"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/internal/users/{userId}/addresses/{addressId}", USER_ID, ADDRESS_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getAndUpdateMyProfileExtractUserIdFromJwtAndValidatePayload() throws Exception {
        UserProfileResponse profile = new UserProfileResponse(
                USER_ID, "jane@example.com", "Jane", "Doe", "555-0100",
                "https://cdn.example.com/a.png", Instant.now(), Instant.now()
        );
        when(getMyProfileQueryHandler.handle(new GetMyProfileQuery(USER_ID))).thenReturn(profile);

        mockMvc.perform(get("/api/v1/users/me")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.data.email").value("jane@example.com"));

        UpdateProfileRequest invalidRequest = new UpdateProfileRequest(" ", "", null, null);
        mockMvc.perform(put("/api/v1/users/me")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors.lastName").exists());

        verify(updateProfileCommandHandler, never()).handle(any());

        UpdateProfileRequest validRequest = new UpdateProfileRequest(
                "Jane", "Doe", "555-0100", "https://cdn.example.com/a.png"
        );
        when(updateProfileCommandHandler.handle(eq(new UpdateProfileCommand(
                USER_ID, "Jane", "Doe", "555-0100", "https://cdn.example.com/a.png"
        )))).thenReturn(profile);

        mockMvc.perform(put("/api/v1/users/me")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.firstName").value("Jane"));
    }

    @Test
    void addressCrudEndpointsValidateInputAndEnforceOwnershipErrors() throws Exception {
        AddressResponse address = new AddressResponse(
                ADDRESS_ID, USER_ID, "Home", "Jane Doe", "123 Market St", null,
                "Austin", "TX", "78701", "US", true, Instant.now()
        );
        when(listMyAddressesQueryHandler.handle(new ListMyAddressesQuery(USER_ID)))
                .thenReturn(List.of(address));

        mockMvc.perform(get("/api/v1/users/me/addresses")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(ADDRESS_ID.toString()))
                .andExpect(jsonPath("$.data[0].isDefault").value(true));

        AddressRequest invalidAddress = new AddressRequest(
                "", " ", "", null, "", null, "", "", false
        );
        mockMvc.perform(post("/api/v1/users/me/addresses")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidAddress)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.label").exists())
                .andExpect(jsonPath("$.fieldErrors.postalCode").exists());

        AddressRequest validAddress = new AddressRequest(
                "Home", "Jane Doe", "123 Market St", null, "Austin", "TX", "78701", "US", true
        );
        when(addAddressCommandHandler.handle(eq(new AddAddressCommand(
                USER_ID, "Home", "Jane Doe", "123 Market St", null, "Austin", "TX", "78701", "US", true
        )))).thenReturn(address);

        mockMvc.perform(post("/api/v1/users/me/addresses")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validAddress)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(ADDRESS_ID.toString()))
                .andExpect(jsonPath("$.data.isDefault").value(true));

        when(updateAddressCommandHandler.handle(eq(new UpdateAddressCommand(
                USER_ID, ADDRESS_ID, "Home", "Jane Doe", "123 Market St", null, "Austin", "TX", "78701", "US", true
        )))).thenReturn(address);

        mockMvc.perform(put("/api/v1/users/me/addresses/{id}", ADDRESS_ID)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validAddress)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.label").value("Home"));

        mockMvc.perform(delete("/api/v1/users/me/addresses/{id}", ADDRESS_ID)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(deleteAddressCommandHandler).handle(new DeleteAddressCommand(USER_ID, ADDRESS_ID));

        doThrow(new ForbiddenException("ADDRESS_OWNERSHIP_DENIED", "Forbidden"))
                .when(deleteAddressCommandHandler).handle(new DeleteAddressCommand(USER_ID, ADDRESS_ID));
        mockMvc.perform(delete("/api/v1/users/me/addresses/{id}", ADDRESS_ID)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ADDRESS_OWNERSHIP_DENIED"));
    }

    @Test
    void internalUserAddressEndpointReturnsAddressAndPropagatesNotFoundOrForbidden() throws Exception {
        AddressResponse address = new AddressResponse(
                ADDRESS_ID, USER_ID, "Home", "Jane Doe", "123 Market St", null,
                "Austin", "TX", "78701", "US", true, Instant.now()
        );
        when(getInternalUserAddressQueryHandler.handle(new GetInternalUserAddressQuery(USER_ID, ADDRESS_ID)))
                .thenReturn(address);

        mockMvc.perform(get("/api/v1/internal/users/{userId}/addresses/{addressId}", USER_ID, ADDRESS_ID)
                        .with(jwt().jwt(j -> j.subject(UUID.randomUUID().toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_SERVICE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(ADDRESS_ID.toString()))
                .andExpect(jsonPath("$.data.userId").value(USER_ID.toString()));

        UUID missingId = UUID.randomUUID();
        when(getInternalUserAddressQueryHandler.handle(new GetInternalUserAddressQuery(USER_ID, missingId)))
                .thenThrow(new ResourceNotFoundException("ADDRESS_NOT_FOUND", "Not found"));

        mockMvc.perform(get("/api/v1/internal/users/{userId}/addresses/{addressId}", USER_ID, missingId)
                        .with(jwt().jwt(j -> j.subject(UUID.randomUUID().toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_SERVICE"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("ADDRESS_NOT_FOUND"));
    }
}
