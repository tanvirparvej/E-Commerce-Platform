package com.ecommerce.user.application.command;

import com.ecommerce.user.domain.model.ProcessedEvent;
import com.ecommerce.user.domain.model.UserProfile;
import com.ecommerce.user.domain.repository.ProcessedEventRepository;
import com.ecommerce.user.domain.repository.UserProfileWriteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProvisionUserProfileCommandHandlerTest {

    @Mock
    private UserProfileWriteRepository userProfileWriteRepository;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    @InjectMocks
    private ProvisionUserProfileCommandHandler handler;

    @Test
    void provisionsProfileAndRecordsProcessedEventOnFirstDelivery() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        ProvisionUserProfileCommand command = new ProvisionUserProfileCommand(
                eventId, "UserRegisteredEvent", userId, "alice@example.com", "Alice", "Smith"
        );

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(userProfileWriteRepository.existsById(userId)).thenReturn(false);

        handler.handle(command);

        ArgumentCaptor<UserProfile> profileCaptor = ArgumentCaptor.forClass(UserProfile.class);
        verify(userProfileWriteRepository).save(profileCaptor.capture());
        UserProfile savedProfile = profileCaptor.getValue();
        assertThat(savedProfile.getUserId()).isEqualTo(userId);
        assertThat(savedProfile.getEmail()).isEqualTo("alice@example.com");
        assertThat(savedProfile.getFirstName()).isEqualTo("Alice");
        assertThat(savedProfile.getLastName()).isEqualTo("Smith");

        ArgumentCaptor<ProcessedEvent> eventCaptor = ArgumentCaptor.forClass(ProcessedEvent.class);
        verify(processedEventRepository).save(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getEventId()).isEqualTo(eventId);
        assertThat(eventCaptor.getValue().getEventType()).isEqualTo("UserRegisteredEvent");
    }

    @Test
    void skipsDuplicateEventIdIdempotently() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        ProvisionUserProfileCommand command = new ProvisionUserProfileCommand(
                eventId, "UserRegisteredEvent", userId, "alice@example.com", "Alice", "Smith"
        );

        when(processedEventRepository.existsById(eventId)).thenReturn(true);

        handler.handle(command);

        verify(userProfileWriteRepository, never()).existsById(any());
        verify(userProfileWriteRepository, never()).save(any());
        verify(processedEventRepository, never()).save(any());
    }

    @Test
    void recordsProcessedEventWithoutOverwritingWhenProfileAlreadyExists() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        ProvisionUserProfileCommand command = new ProvisionUserProfileCommand(
                eventId, "UserRegisteredEvent", userId, "alice@example.com", "Alice", "Smith"
        );

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        when(userProfileWriteRepository.existsById(userId)).thenReturn(true);

        handler.handle(command);

        verify(userProfileWriteRepository, never()).save(any());
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }
}
