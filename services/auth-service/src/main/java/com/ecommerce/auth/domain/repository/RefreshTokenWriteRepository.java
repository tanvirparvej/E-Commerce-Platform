package com.ecommerce.auth.domain.repository;

import com.ecommerce.auth.domain.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Write-side repository for opaque refresh token hashes.
 */
public interface RefreshTokenWriteRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
