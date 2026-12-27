package com.schoolmanagement.shared.security;

import java.util.Set;
import java.util.UUID;

/**
 * The authenticated principal, built from JWT claims. {@code schoolId} is null for a
 * Super Administrator who has not selected a school.
 */
public record AuthenticatedUser(
        UUID userId,
        String username,
        UUID schoolId,
        Set<String> roles,
        Set<String> permissions,
        boolean superAdministrator) {

    public AuthenticatedUser {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }

    public boolean hasPermission(String permissionCode) {
        return superAdministrator || permissions.contains(permissionCode);
    }
}
