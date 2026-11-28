package com.ecommerce.auth.domain.exception;

import com.ecommerce.common.exception.ResourceNotFoundException;

/**
 * Thrown when a required RBAC role is missing from auth_db.
 */
public class RoleNotFoundException extends ResourceNotFoundException {

    public RoleNotFoundException(String roleName) {
        super("ROLE_NOT_FOUND", "Required role not found: " + roleName);
    }
}
