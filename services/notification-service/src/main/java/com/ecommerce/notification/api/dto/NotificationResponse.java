package com.ecommerce.notification.api.dto;

import com.ecommerce.notification.domain.model.Notification;
import com.ecommerce.notification.domain.model.NotificationChannel;
import com.ecommerce.notification.domain.model.NotificationStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Read-side projection DTO representing a user notification.
 */
public record NotificationResponse(
        UUID id,
        UUID userId,
        NotificationChannel channel,
        String templateCode,
        String subject,
        String body,
        NotificationStatus status,
        Instant readAt,
        Instant createdAt
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getUserId(),
                notification.getChannel(),
                notification.getTemplateCode(),
                notification.getSubject(),
                notification.getBody(),
                notification.getStatus(),
                notification.getReadAt(),
                notification.getCreatedAt()
        );
    }
}
