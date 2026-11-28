package com.ecommerce.notification.application.command;

import com.ecommerce.notification.api.dto.NotificationResponse;
import com.ecommerce.notification.domain.exception.NotificationNotFoundException;
import com.ecommerce.notification.domain.exception.NotificationOwnershipException;
import com.ecommerce.notification.domain.model.Notification;
import com.ecommerce.notification.domain.repository.NotificationWriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CQRS write-side handler marking a user's notification as read after verifying ownership.
 */
@Service
public class MarkNotificationReadCommandHandler {

    private final NotificationWriteRepository notificationWriteRepository;

    public MarkNotificationReadCommandHandler(NotificationWriteRepository notificationWriteRepository) {
        this.notificationWriteRepository = notificationWriteRepository;
    }

    @Transactional
    public NotificationResponse handle(MarkNotificationReadCommand command) {
        Notification notification = notificationWriteRepository.findById(command.notificationId())
                .orElseThrow(() -> new NotificationNotFoundException(command.notificationId()));

        if (notification.getUserId() == null || !notification.getUserId().equals(command.userId())) {
            throw new NotificationOwnershipException(command.notificationId());
        }

        notification.markAsRead();
        Notification saved = notificationWriteRepository.save(notification);
        return NotificationResponse.from(saved);
    }
}
