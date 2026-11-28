package com.ecommerce.notification.application.command;

import com.ecommerce.notification.domain.model.Notification;
import com.ecommerce.notification.domain.model.NotificationChannel;
import com.ecommerce.notification.domain.model.NotificationStatus;
import com.ecommerce.notification.domain.model.ProcessedEvent;
import com.ecommerce.notification.domain.repository.NotificationWriteRepository;
import com.ecommerce.notification.domain.repository.ProcessedEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DispatchNotificationCommandHandlerTest {

    @Mock
    private ProcessedEventRepository processedEventRepository;

    @Mock
    private NotificationWriteRepository notificationWriteRepository;

    @Mock
    private EmailDeliveryPort emailDeliveryPort;

    private DispatchNotificationCommandHandler handler;

    @BeforeEach
    void setUp() {
        handler = new DispatchNotificationCommandHandler(
                processedEventRepository,
                notificationWriteRepository,
                emailDeliveryPort
        );
    }

    @Test
    void deduplicatesAlreadyProcessedEvent() {
        UUID eventId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(true);

        DispatchNotificationCommand command = sampleCommand(eventId, UUID.randomUUID(), "alice@example.com");
        handler.handle(command);

        verify(processedEventRepository, never()).save(any());
        verifyNoInteractions(notificationWriteRepository);
        verifyNoInteractions(emailDeliveryPort);
    }

    @Test
    void createsInAppNotificationAndSkipsEmailWhenMailDisabled() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(emailDeliveryPort.isEnabled()).thenReturn(false);

        handler.handle(sampleCommand(eventId, userId, "alice@example.com"));

        ArgumentCaptor<ProcessedEvent> eventCaptor = ArgumentCaptor.forClass(ProcessedEvent.class);
        verify(processedEventRepository).save(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getEventId()).isEqualTo(eventId);

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationWriteRepository, times(1)).save(notifCaptor.capture());
        Notification saved = notifCaptor.getValue();
        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getChannel()).isEqualTo(NotificationChannel.IN_APP);
        assertThat(saved.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(saved.getTemplateCode()).isEqualTo("ORDER_CONFIRMED");

        verify(emailDeliveryPort, never()).sendHtmlEmail(any(), any(), any());
    }

    @Test
    void createsBothInAppAndSentEmailNotificationsWhenMailEnabled() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(emailDeliveryPort.isEnabled()).thenReturn(true);

        DispatchNotificationCommand command = sampleCommand(eventId, userId, "alice@example.com");
        handler.handle(command);

        verify(emailDeliveryPort).sendHtmlEmail("alice@example.com", command.subject(), command.htmlBody());

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationWriteRepository, times(2)).save(notifCaptor.capture());
        List<Notification> saved = notifCaptor.getAllValues();

        assertThat(saved.get(0).getChannel()).isEqualTo(NotificationChannel.IN_APP);
        assertThat(saved.get(0).getStatus()).isEqualTo(NotificationStatus.SENT);

        assertThat(saved.get(1).getChannel()).isEqualTo(NotificationChannel.EMAIL);
        assertThat(saved.get(1).getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(saved.get(1).getUserId()).isEqualTo(userId);
    }

    @Test
    void recordsFailedEmailNotificationWhenSmtpFailsWithoutLosingInAppNotification() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(emailDeliveryPort.isEnabled()).thenReturn(true);
        doThrow(new MailSendException("SMTP server unavailable"))
                .when(emailDeliveryPort).sendHtmlEmail(any(), any(), any());

        handler.handle(sampleCommand(eventId, userId, "alice@example.com"));

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationWriteRepository, times(2)).save(notifCaptor.capture());
        List<Notification> saved = notifCaptor.getAllValues();

        assertThat(saved.get(0).getChannel()).isEqualTo(NotificationChannel.IN_APP);
        assertThat(saved.get(0).getStatus()).isEqualTo(NotificationStatus.SENT);

        assertThat(saved.get(1).getChannel()).isEqualTo(NotificationChannel.EMAIL);
        assertThat(saved.get(1).getStatus()).isEqualTo(NotificationStatus.FAILED);
    }

    @Test
    void skipsEmailWhenRecipientEmailIsMissingEvenIfMailEnabled() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(emailDeliveryPort.isEnabled()).thenReturn(true);

        handler.handle(sampleCommand(eventId, userId, "  "));

        verify(notificationWriteRepository, times(1)).save(any());
        verify(emailDeliveryPort, never()).sendHtmlEmail(any(), any(), any());
    }

    private static DispatchNotificationCommand sampleCommand(UUID eventId, UUID userId, String email) {
        return new DispatchNotificationCommand(
                eventId,
                "order.confirmed",
                userId,
                email,
                "ORDER_CONFIRMED",
                "Order Confirmed: ORD-1001",
                "Your order ORD-1001 has been confirmed.",
                "<p>Your order ORD-1001 has been confirmed.</p>"
        );
    }
}
