package com.ecommerce.notification.domain.exception;

import com.ecommerce.common.exception.ForbiddenException;

import java.util.UUID;

/**
 * Thrown when an authenticated user attempts to access or modify another user's notification (HTTP 403).
 */
public class NotificationOwnershipException extends ForbiddenException {

    public NotificationOwnershipException(UUID notificationId) {
        super("NOTIFICATION_OWNERSHIP_DENIED", "You do not have permission to access notification: " + notificationId);
    }
}
