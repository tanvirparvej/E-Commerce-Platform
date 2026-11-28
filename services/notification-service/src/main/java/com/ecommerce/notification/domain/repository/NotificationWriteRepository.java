package com.ecommerce.notification.domain.repository;

import com.ecommerce.notification.domain.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * CQRS write-side repository for persisting and mutating notification records.
 */
public interface NotificationWriteRepository extends JpaRepository<Notification, UUID> {
}
