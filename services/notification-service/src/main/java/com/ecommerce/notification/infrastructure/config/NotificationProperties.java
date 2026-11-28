package com.ecommerce.notification.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed configuration properties for notification delivery channels and Kafka consumers.
 */
@ConfigurationProperties(prefix = "notification")
public record NotificationProperties(
        Mail mail,
        Kafka kafka
) {
    public NotificationProperties {
        if (mail == null) {
            mail = new Mail(false, "no-reply@ecommerce.local");
        }
        if (kafka == null) {
            kafka = new Kafka(true);
        }
    }

    public record Mail(
            boolean enabled,
            String from
    ) {
        public Mail {
            if (from == null || from.isBlank()) {
                from = "no-reply@ecommerce.local";
            }
        }
    }

    public record Kafka(
            boolean listenerEnabled
    ) {
    }
}
