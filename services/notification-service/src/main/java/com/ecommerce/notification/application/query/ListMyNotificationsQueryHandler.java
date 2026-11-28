package com.ecommerce.notification.application.query;

import com.ecommerce.common.api.PageResponse;
import com.ecommerce.notification.api.dto.NotificationResponse;
import com.ecommerce.notification.domain.model.NotificationChannel;
import com.ecommerce.notification.domain.repository.NotificationReadRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CQRS read-side handler returning paginated notifications for the authenticated user.
 */
@Service
public class ListMyNotificationsQueryHandler {

    private final NotificationReadRepository notificationReadRepository;

    public ListMyNotificationsQueryHandler(NotificationReadRepository notificationReadRepository) {
        this.notificationReadRepository = notificationReadRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> handle(ListMyNotificationsQuery query) {
        int safePage = Math.max(0, query.page());
        int safeSize = Math.min(Math.max(1, query.size()), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        NotificationChannel targetChannel = query.channel() != null ? query.channel() : NotificationChannel.IN_APP;

        Page<NotificationResponse> page = notificationReadRepository.findByUserIdAndChannel(
                query.userId(),
                targetChannel,
                pageable
        );

        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }
}
