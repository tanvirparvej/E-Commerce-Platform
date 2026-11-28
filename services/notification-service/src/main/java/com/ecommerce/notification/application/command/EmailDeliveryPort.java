package com.ecommerce.notification.application.command;

/**
 * Outbound port for sending HTML email notifications.
 */
public interface EmailDeliveryPort {

    /**
     * @return {@code true} when SMTP email dispatch is enabled.
     */
    boolean isEnabled();

    /**
     * Sends an HTML email to the given recipient.
     */
    void sendHtmlEmail(String recipientEmail, String subject, String htmlBody);
}
