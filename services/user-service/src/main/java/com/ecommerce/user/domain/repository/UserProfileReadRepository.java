package com.ecommerce.user.domain.repository;

import com.ecommerce.user.api.dto.UserProfileResponse;
import com.ecommerce.user.domain.model.UserProfile;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

/**
 * CQRS read-side projection repository for customer profiles.
 */
public interface UserProfileReadRepository extends Repository<UserProfile, UUID> {

    @Query("""
            SELECT new com.ecommerce.user.api.dto.UserProfileResponse(
                u.userId, u.email, u.firstName, u.lastName, u.phone, u.avatarUrl, u.createdAt, u.updatedAt
            )
            FROM UserProfile u
            WHERE u.userId = :userId
            """)
    Optional<UserProfileResponse> findProfileByUserId(@Param("userId") UUID userId);
}
