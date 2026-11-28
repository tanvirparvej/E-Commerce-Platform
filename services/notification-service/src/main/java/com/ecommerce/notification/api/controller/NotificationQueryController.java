package com.ecommerce.notification.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.api.PageResponse;
import com.ecommerce.common.security.SecurityUser;
import com.ecommerce.common.security.SecurityUserExtractor;
import com.ecommerce.notification.api.dto.NotificationResponse;
import com.ecommerce.notification.application.query.ListMyNotificationsQuery;
import com.ecommerce.notification.application.query.ListMyNotificationsQueryHandler;
import com.ecommerce.notification.domain.model.NotificationChannel;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * CQRS Query controller for reading the authenticated user's notification feed.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notification Queries", description = "Read-side endpoints for user notifications")
public class NotificationQueryController {

    private final ListMyNotificationsQueryHandler listMyNotificationsQueryHandler;

    public NotificationQueryController(ListMyNotificationsQueryHandler listMyNotificationsQueryHandler) {
        this.listMyNotificationsQueryHandler = listMyNotificationsQueryHandler;
    }

    @GetMapping("/me")
    @Operation(summary = "List my notifications", description = "Returns paginated notifications for the authenticated user")
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> listMyNotifications(
            @RequestParam(required = false) NotificationChannel channel,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        PageResponse<NotificationResponse> response = listMyNotificationsQueryHandler.handle(
                new ListMyNotificationsQuery(user.userId(), channel, page, size)
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
