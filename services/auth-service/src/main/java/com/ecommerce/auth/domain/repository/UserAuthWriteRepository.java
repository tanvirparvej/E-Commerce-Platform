package com.ecommerce.auth.domain.repository;

import com.ecommerce.auth.domain.model.UserAuth;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Write-side repository for user authentication credentials.
 */
public interface UserAuthWriteRepository extends JpaRepository<UserAuth, UUID> {

    Optional<UserAuth> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);
}
