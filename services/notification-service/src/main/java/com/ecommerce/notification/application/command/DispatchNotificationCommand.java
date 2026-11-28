package com.ecommerce.notification.application.command;

import java.util.UUID;

/**
 * CQRS command carrying rendered notification content derived from a domain event.
 */
public record DispatchNotificationCommand(
        UUID eventId,
        String eventType,
        UUID userId,
        String recipientEmail,
        String templateCode,
        String subject,
        String inAppBody,
        String htmlBody
) {
}
