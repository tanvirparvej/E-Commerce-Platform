package com.ecommerce.notification.application.command;

import com.ecommerce.notification.api.dto.NotificationResponse;
import com.ecommerce.notification.domain.exception.NotificationNotFoundException;
import com.ecommerce.notification.domain.exception.NotificationOwnershipException;
import com.ecommerce.notification.domain.model.Notification;
import com.ecommerce.notification.domain.model.NotificationChannel;
import com.ecommerce.notification.domain.model.NotificationStatus;
import com.ecommerce.notification.domain.repository.NotificationWriteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MarkNotificationReadCommandHandlerTest {

    @Mock
    private NotificationWriteRepository notificationWriteRepository;

    private MarkNotificationReadCommandHandler handler;

    @BeforeEach
    void setUp() {
        handler = new MarkNotificationReadCommandHandler(notificationWriteRepository);
    }

    @Test
    void marksNotificationReadWhenOwnedByUser() {
        UUID ownerId = UUID.randomUUID();
        Notification notification = Notification.create(
                ownerId, NotificationChannel.IN_APP, "ORDER_CONFIRMED",
                "Order Confirmed", "Your order is confirmed", NotificationStatus.SENT
        );
        when(notificationWriteRepository.findById(notification.getId())).thenReturn(Optional.of(notification));
        when(notificationWriteRepository.save(notification)).thenReturn(notification);

        NotificationResponse response = handler.handle(new MarkNotificationReadCommand(notification.getId(), ownerId));

        assertThat(response.id()).isEqualTo(notification.getId());
        assertThat(response.readAt()).isNotNull();
        verify(notificationWriteRepository).save(notification);

        Instant firstReadAt = response.readAt();
        NotificationResponse secondResponse = handler.handle(new MarkNotificationReadCommand(notification.getId(), ownerId));
        assertThat(secondResponse.readAt()).isEqualTo(firstReadAt);
    }

    @Test
    void throwsNotFoundWhenNotificationMissing() {
        UUID id = UUID.randomUUID();
        when(notificationWriteRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new MarkNotificationReadCommand(id, UUID.randomUUID())))
                .isInstanceOf(NotificationNotFoundException.class);
        verify(notificationWriteRepository, never()).save(any());
    }

    @Test
    void throwsForbiddenWhenNotificationOwnedByAnotherUser() {
        UUID ownerId = UUID.randomUUID();
        UUID callerId = UUID.randomUUID();
        Notification notification = Notification.create(
                ownerId, NotificationChannel.IN_APP, "ORDER_CONFIRMED",
                "Order Confirmed", "Your order is confirmed", NotificationStatus.SENT
        );
        when(notificationWriteRepository.findById(notification.getId())).thenReturn(Optional.of(notification));

        assertThatThrownBy(() -> handler.handle(new MarkNotificationReadCommand(notification.getId(), callerId)))
                .isInstanceOf(NotificationOwnershipException.class);
        verify(notificationWriteRepository, never()).save(any());
    }
}
