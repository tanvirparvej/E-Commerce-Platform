package com.ecommerce.notification.application.command;

import java.util.UUID;

/**
 * CQRS command to mark a notification as read by its owner.
 */
public record MarkNotificationReadCommand(
        UUID notificationId,
        UUID userId
) {
}
