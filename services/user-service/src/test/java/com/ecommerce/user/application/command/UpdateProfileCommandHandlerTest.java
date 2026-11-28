package com.ecommerce.user.application.command;

import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.user.api.dto.UserProfileResponse;
import com.ecommerce.user.domain.model.UserProfile;
import com.ecommerce.user.domain.repository.UserProfileWriteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UpdateProfileCommandHandlerTest {

    @Mock
    private UserProfileWriteRepository userProfileWriteRepository;

    @InjectMocks
    private UpdateProfileCommandHandler handler;

    @Test
    void updatesExistingProfileAndReturnsResponse() {
        UUID userId = UUID.randomUUID();
        UserProfile existing = new UserProfile(userId, "jane@example.com", "Jane", "Doe");
        when(userProfileWriteRepository.findById(userId)).thenReturn(Optional.of(existing));
        when(userProfileWriteRepository.save(existing)).thenReturn(existing);

        UserProfileResponse response = handler.handle(new UpdateProfileCommand(
                userId, "Janet", "Roe", "+1-555-0199", "https://cdn.example.com/avatar.png"
        ));

        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.email()).isEqualTo("jane@example.com");
        assertThat(response.firstName()).isEqualTo("Janet");
        assertThat(response.lastName()).isEqualTo("Roe");
        assertThat(response.phone()).isEqualTo("+1-555-0199");
        assertThat(response.avatarUrl()).isEqualTo("https://cdn.example.com/avatar.png");
        verify(userProfileWriteRepository).save(existing);
    }

    @Test
    void throwsNotFoundWhenProfileDoesNotExist() {
        UUID userId = UUID.randomUUID();
        when(userProfileWriteRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new UpdateProfileCommand(
                userId, "Janet", "Roe", null, null
        )))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(userId.toString());

        verify(userProfileWriteRepository, never()).save(any());
    }
}
