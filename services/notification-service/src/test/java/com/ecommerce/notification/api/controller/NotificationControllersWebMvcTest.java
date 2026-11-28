package com.ecommerce.notification.api.controller;

import com.ecommerce.common.api.PageResponse;
import com.ecommerce.common.web.GlobalExceptionHandler;
import com.ecommerce.notification.api.dto.NotificationResponse;
import com.ecommerce.notification.application.command.MarkNotificationReadCommand;
import com.ecommerce.notification.application.command.MarkNotificationReadCommandHandler;
import com.ecommerce.notification.application.query.ListMyNotificationsQuery;
import com.ecommerce.notification.application.query.ListMyNotificationsQueryHandler;
import com.ecommerce.notification.domain.exception.NotificationNotFoundException;
import com.ecommerce.notification.domain.exception.NotificationOwnershipException;
import com.ecommerce.notification.domain.model.NotificationChannel;
import com.ecommerce.notification.domain.model.NotificationStatus;
import com.ecommerce.notification.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        NotificationQueryController.class,
        NotificationCommandController.class
})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class NotificationControllersWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private ListMyNotificationsQueryHandler listMyNotificationsQueryHandler;

    @MockitoBean
    private MarkNotificationReadCommandHandler markNotificationReadCommandHandler;

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID NOTIFICATION_ID = UUID.randomUUID();

    @Test
    void endpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/notifications/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/v1/notifications/{id}/read", NOTIFICATION_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listMyNotificationsReturnsPaginatedResponseForAuthenticatedUser() throws Exception {
        NotificationResponse item = new NotificationResponse(
                NOTIFICATION_ID, USER_ID, NotificationChannel.IN_APP, "ORDER_CONFIRMED",
                "Order Confirmed: ORD-1001", "Your order ORD-1001 has been confirmed.",
                NotificationStatus.SENT, null, Instant.now()
        );
        when(listMyNotificationsQueryHandler.handle(new ListMyNotificationsQuery(USER_ID, null, 0, 20)))
                .thenReturn(new PageResponse<>(List.of(item), 0, 20, 1, 1, true));

        mockMvc.perform(get("/api/v1/notifications/me")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].id").value(NOTIFICATION_ID.toString()))
                .andExpect(jsonPath("$.data.items[0].templateCode").value("ORDER_CONFIRMED"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void markAsReadUpdatesReadTimestampAndPropagatesOwnershipAndNotFoundErrors() throws Exception {
        Instant readAt = Instant.now();
        NotificationResponse updated = new NotificationResponse(
                NOTIFICATION_ID, USER_ID, NotificationChannel.IN_APP, "ORDER_CONFIRMED",
                "Order Confirmed: ORD-1001", "Your order ORD-1001 has been confirmed.",
                NotificationStatus.SENT, readAt, Instant.now()
        );
        when(markNotificationReadCommandHandler.handle(new MarkNotificationReadCommand(NOTIFICATION_ID, USER_ID)))
                .thenReturn(updated);

        mockMvc.perform(patch("/api/v1/notifications/{id}/read", NOTIFICATION_ID)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(NOTIFICATION_ID.toString()))
                .andExpect(jsonPath("$.data.readAt").exists());

        UUID otherNotificationId = UUID.randomUUID();
        when(markNotificationReadCommandHandler.handle(new MarkNotificationReadCommand(otherNotificationId, USER_ID)))
                .thenThrow(new NotificationOwnershipException(otherNotificationId));

        mockMvc.perform(patch("/api/v1/notifications/{id}/read", otherNotificationId)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("NOTIFICATION_OWNERSHIP_DENIED"));

        UUID missingId = UUID.randomUUID();
        when(markNotificationReadCommandHandler.handle(new MarkNotificationReadCommand(missingId, USER_ID)))
                .thenThrow(new NotificationNotFoundException(missingId));

        mockMvc.perform(patch("/api/v1/notifications/{id}/read", missingId)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOTIFICATION_NOT_FOUND"));
    }
}
