package com.ecommerce.notification.application.query;

import com.ecommerce.notification.domain.model.NotificationChannel;

import java.util.UUID;

/**
 * CQRS query requesting a user's paginated notifications.
 */
public record ListMyNotificationsQuery(
        UUID userId,
        NotificationChannel channel,
        int page,
        int size
) {
}
