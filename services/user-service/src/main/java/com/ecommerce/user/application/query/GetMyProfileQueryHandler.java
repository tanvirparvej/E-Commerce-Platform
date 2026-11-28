package com.ecommerce.user.application.query;

import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.user.api.dto.UserProfileResponse;
import com.ecommerce.user.domain.repository.UserProfileReadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CQRS read-side handler retrieving a customer's profile projection.
 */
@Service
public class GetMyProfileQueryHandler {

    private final UserProfileReadRepository userProfileReadRepository;

    public GetMyProfileQueryHandler(UserProfileReadRepository userProfileReadRepository) {
        this.userProfileReadRepository = userProfileReadRepository;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse handle(GetMyProfileQuery query) {
        return userProfileReadRepository.findProfileByUserId(query.userId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "USER_PROFILE_NOT_FOUND",
                        "User profile not found for userId: " + query.userId()
                ));
    }
}
