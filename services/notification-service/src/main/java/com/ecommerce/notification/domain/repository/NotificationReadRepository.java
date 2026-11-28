package com.ecommerce.notification.domain.repository;

import com.ecommerce.notification.api.dto.NotificationResponse;
import com.ecommerce.notification.domain.model.Notification;
import com.ecommerce.notification.domain.model.NotificationChannel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

/**
 * CQRS read-side repository projecting notification feed entries directly into DTOs.
 */
public interface NotificationReadRepository extends Repository<Notification, UUID> {

    @Query("""
            SELECT new com.ecommerce.notification.api.dto.NotificationResponse(
                n.id, n.userId, n.channel, n.templateCode, n.subject, n.body, n.status, n.readAt, n.createdAt
            )
            FROM Notification n
            WHERE n.userId = :userId
              AND n.channel = :channel
            ORDER BY n.createdAt DESC
            """)
    Page<NotificationResponse> findByUserIdAndChannel(
            @Param("userId") UUID userId,
            @Param("channel") NotificationChannel channel,
            Pageable pageable
    );
}
