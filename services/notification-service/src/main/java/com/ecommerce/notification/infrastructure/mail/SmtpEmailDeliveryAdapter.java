package com.ecommerce.notification.infrastructure.mail;

import com.ecommerce.notification.application.command.EmailDeliveryPort;
import com.ecommerce.notification.infrastructure.config.NotificationProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * SMTP email adapter backed by Spring's {@link JavaMailSender}, gated by {@code notification.mail.enabled}.
 */
@Component
public class SmtpEmailDeliveryAdapter implements EmailDeliveryPort {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final NotificationProperties properties;

    public SmtpEmailDeliveryAdapter(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            NotificationProperties properties
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.properties = properties;
    }

    @Override
    public boolean isEnabled() {
        return properties.mail().enabled();
    }

    @Override
    public void sendHtmlEmail(String recipientEmail, String subject, String htmlBody) {
        if (!isEnabled()) {
            return;
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new IllegalStateException("Email delivery is enabled but no JavaMailSender bean is available");
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.mail().from());
            helper.setTo(recipientEmail);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
            mailSender.send(message);
        } catch (MessagingException ex) {
            throw new IllegalStateException("Failed to build MIME email message", ex);
        }
    }
}
