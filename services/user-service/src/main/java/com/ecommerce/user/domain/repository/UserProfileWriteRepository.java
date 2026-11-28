package com.ecommerce.user.domain.repository;

import com.ecommerce.user.domain.model.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * CQRS write-side JPA repository for {@link UserProfile} aggregates.
 */
public interface UserProfileWriteRepository extends JpaRepository<UserProfile, UUID> {
}
