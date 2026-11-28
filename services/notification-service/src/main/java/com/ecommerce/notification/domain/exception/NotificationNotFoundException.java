package com.ecommerce.notification.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

import java.util.UUID;

/**
 * Thrown when a requested notification cannot be found (HTTP 404).
 */
public class NotificationNotFoundException extends ResourceNotFoundException {

    public NotificationNotFoundException(UUID notificationId) {
        super("NOTIFICATION_NOT_FOUND", "Notification not found: " + notificationId);
    }
}
