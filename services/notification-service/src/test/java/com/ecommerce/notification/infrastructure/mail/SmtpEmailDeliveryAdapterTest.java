package com.ecommerce.notification.infrastructure.mail;

import com.ecommerce.notification.infrastructure.config.NotificationProperties;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SmtpEmailDeliveryAdapterTest {

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Mock
    private JavaMailSender javaMailSender;

    @Test
    void doesNothingWhenMailIsDisabled() {
        NotificationProperties properties = new NotificationProperties(
                new NotificationProperties.Mail(false, "no-reply@ecommerce.local"),
                new NotificationProperties.Kafka(true)
        );
        SmtpEmailDeliveryAdapter adapter = new SmtpEmailDeliveryAdapter(mailSenderProvider, properties);

        assertThat(adapter.isEnabled()).isFalse();
        adapter.sendHtmlEmail("alice@example.com", "Subject", "<p>Hello</p>");

        verifyNoInteractions(mailSenderProvider, javaMailSender);
    }

    @Test
    void sendsMimeMessageWhenMailIsEnabled() {
        NotificationProperties properties = new NotificationProperties(
                new NotificationProperties.Mail(true, "no-reply@ecommerce.local"),
                new NotificationProperties.Kafka(true)
        );
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSenderProvider.getIfAvailable()).thenReturn(javaMailSender);
        when(javaMailSender.createMimeMessage()).thenReturn(mimeMessage);

        SmtpEmailDeliveryAdapter adapter = new SmtpEmailDeliveryAdapter(mailSenderProvider, properties);
        assertThat(adapter.isEnabled()).isTrue();

        adapter.sendHtmlEmail("alice@example.com", "Order Confirmed", "<p>Confirmed</p>");

        verify(javaMailSender).send(mimeMessage);
    }

    @Test
    void throwsWhenMailEnabledButMailSenderMissing() {
        NotificationProperties properties = new NotificationProperties(
                new NotificationProperties.Mail(true, "no-reply@ecommerce.local"),
                new NotificationProperties.Kafka(true)
        );
        when(mailSenderProvider.getIfAvailable()).thenReturn(null);

        SmtpEmailDeliveryAdapter adapter = new SmtpEmailDeliveryAdapter(mailSenderProvider, properties);

        assertThatThrownBy(() -> adapter.sendHtmlEmail("alice@example.com", "Subject", "<p>Body</p>"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JavaMailSender");
    }
}
