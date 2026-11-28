package com.ecommerce.auth.domain.repository;

import com.ecommerce.auth.domain.model.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Write-side repository for RBAC roles.
 */
public interface RoleWriteRepository extends JpaRepository<Role, Integer> {

    Optional<Role> findByName(String name);
}
