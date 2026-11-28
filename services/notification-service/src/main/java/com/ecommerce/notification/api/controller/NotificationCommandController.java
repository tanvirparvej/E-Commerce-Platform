package com.ecommerce.notification.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.security.SecurityUser;
import com.ecommerce.common.security.SecurityUserExtractor;
import com.ecommerce.notification.api.dto.NotificationResponse;
import com.ecommerce.notification.application.command.MarkNotificationReadCommand;
import com.ecommerce.notification.application.command.MarkNotificationReadCommandHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * CQRS Command controller for updating notification read state.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notification Commands", description = "Write-side endpoints for managing user notifications")
public class NotificationCommandController {

    private final MarkNotificationReadCommandHandler markNotificationReadCommandHandler;

    public NotificationCommandController(MarkNotificationReadCommandHandler markNotificationReadCommandHandler) {
        this.markNotificationReadCommandHandler = markNotificationReadCommandHandler;
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark notification as read", description = "Marks a notification belonging to the authenticated user as read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsRead(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        NotificationResponse response = markNotificationReadCommandHandler.handle(
                new MarkNotificationReadCommand(id, user.userId())
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
