package com.ecommerce.notification.application.query;

import com.ecommerce.common.api.PageResponse;
import com.ecommerce.notification.api.dto.NotificationResponse;
import com.ecommerce.notification.domain.model.NotificationChannel;
import com.ecommerce.notification.domain.model.NotificationStatus;
import com.ecommerce.notification.domain.repository.NotificationReadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListMyNotificationsQueryHandlerTest {

    @Mock
    private NotificationReadRepository notificationReadRepository;

    private ListMyNotificationsQueryHandler handler;

    @BeforeEach
    void setUp() {
        handler = new ListMyNotificationsQueryHandler(notificationReadRepository);
    }

    @Test
    void defaultsToInAppChannelAndClampsPaginationBounds() {
        UUID userId = UUID.randomUUID();
        NotificationResponse item = new NotificationResponse(
                UUID.randomUUID(), userId, NotificationChannel.IN_APP, "USER_REGISTERED",
                "Welcome", "Welcome body", NotificationStatus.SENT, null, Instant.now()
        );
        when(notificationReadRepository.findByUserIdAndChannel(eq(userId), eq(NotificationChannel.IN_APP), eq(PageRequest.of(0, 100))))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 100), 1));

        PageResponse<NotificationResponse> response = handler.handle(
                new ListMyNotificationsQuery(userId, null, -3, 500)
        );

        assertThat(response.items()).hasSize(1);
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(100);
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.last()).isTrue();

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(notificationReadRepository).findByUserIdAndChannel(eq(userId), eq(NotificationChannel.IN_APP), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    void queriesExplicitEmailChannelWhenRequested() {
        UUID userId = UUID.randomUUID();
        when(notificationReadRepository.findByUserIdAndChannel(eq(userId), eq(NotificationChannel.EMAIL), eq(PageRequest.of(1, 10))))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(1, 10), 0));

        PageResponse<NotificationResponse> response = handler.handle(
                new ListMyNotificationsQuery(userId, NotificationChannel.EMAIL, 1, 10)
        );

        assertThat(response.items()).isEmpty();
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(10);
    }
}
