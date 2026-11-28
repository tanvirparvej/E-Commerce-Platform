package com.ecommerce.notification.application.command;

import com.ecommerce.notification.domain.model.Notification;
import com.ecommerce.notification.domain.model.NotificationChannel;
import com.ecommerce.notification.domain.model.NotificationStatus;
import com.ecommerce.notification.domain.model.ProcessedEvent;
import com.ecommerce.notification.domain.repository.NotificationWriteRepository;
import com.ecommerce.notification.domain.repository.ProcessedEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent command handler that deduplicates incoming domain events via {@code processed_events},
 * stores an {@code IN_APP} notification, and dispatches an optional HTML email.
 */
@Service
public class DispatchNotificationCommandHandler {

    private static final Logger log = LoggerFactory.getLogger(DispatchNotificationCommandHandler.class);

    private final ProcessedEventRepository processedEventRepository;
    private final NotificationWriteRepository notificationWriteRepository;
    private final EmailDeliveryPort emailDeliveryPort;

    public DispatchNotificationCommandHandler(
            ProcessedEventRepository processedEventRepository,
            NotificationWriteRepository notificationWriteRepository,
            EmailDeliveryPort emailDeliveryPort
    ) {
        this.processedEventRepository = processedEventRepository;
        this.notificationWriteRepository = notificationWriteRepository;
        this.emailDeliveryPort = emailDeliveryPort;
    }

    @Transactional
    public void handle(DispatchNotificationCommand command) {
        if (command == null || command.eventId() == null) {
            throw new IllegalArgumentException("DispatchNotificationCommand and eventId must not be null");
        }
        if (processedEventRepository.existsById(command.eventId())) {
            log.debug("Skipping already processed notification eventId={} type={}",
                    command.eventId(), command.eventType());
            return;
        }

        processedEventRepository.save(new ProcessedEvent(command.eventId(), command.eventType()));

        if (command.userId() != null) {
            Notification inApp = Notification.create(
                    command.userId(),
                    NotificationChannel.IN_APP,
                    command.templateCode(),
                    command.subject(),
                    command.inAppBody(),
                    NotificationStatus.SENT
            );
            notificationWriteRepository.save(inApp);
        } else {
            log.warn("Received notification eventId={} template={} without userId; skipping IN_APP row",
                    command.eventId(), command.templateCode());
        }

        dispatchEmailIfEnabled(command);
    }

    private void dispatchEmailIfEnabled(DispatchNotificationCommand command) {
        if (!emailDeliveryPort.isEnabled()) {
            log.debug("Email delivery disabled; skipping SMTP dispatch for eventId={} template={}",
                    command.eventId(), command.templateCode());
            return;
        }
        if (command.recipientEmail() == null || command.recipientEmail().isBlank()) {
            log.warn("Email delivery enabled but recipientEmail is missing for eventId={} template={}",
                    command.eventId(), command.templateCode());
            return;
        }

        NotificationStatus emailStatus = NotificationStatus.SENT;
        try {
            emailDeliveryPort.sendHtmlEmail(command.recipientEmail(), command.subject(), command.htmlBody());
        } catch (RuntimeException ex) {
            emailStatus = NotificationStatus.FAILED;
            log.error("Failed to send email notification for eventId={} template={} to={}",
                    command.eventId(), command.templateCode(), command.recipientEmail(), ex);
        }

        Notification emailRecord = Notification.create(
                command.userId(),
                NotificationChannel.EMAIL,
                command.templateCode(),
                command.subject(),
                command.htmlBody(),
                emailStatus
        );
        notificationWriteRepository.save(emailRecord);
    }
}
