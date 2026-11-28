package com.ecommerce.user.application.command;

import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.user.api.dto.UserProfileResponse;
import com.ecommerce.user.domain.model.UserProfile;
import com.ecommerce.user.domain.repository.UserProfileWriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles updates to an authenticated customer's profile.
 */
@Service
public class UpdateProfileCommandHandler {

    private final UserProfileWriteRepository userProfileWriteRepository;

    public UpdateProfileCommandHandler(UserProfileWriteRepository userProfileWriteRepository) {
        this.userProfileWriteRepository = userProfileWriteRepository;
    }

    @Transactional
    public UserProfileResponse handle(UpdateProfileCommand command) {
        UserProfile profile = userProfileWriteRepository.findById(command.userId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "USER_PROFILE_NOT_FOUND",
                        "User profile not found for userId: " + command.userId()
                ));

        profile.updateProfile(
                command.firstName(),
                command.lastName(),
                command.phone(),
                command.avatarUrl()
        );

        UserProfile saved = userProfileWriteRepository.save(profile);
        return UserProfileResponse.from(saved);
    }
}
