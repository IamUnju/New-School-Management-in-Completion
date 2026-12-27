package com.schoolmanagement.identity.domain.service;

import com.schoolmanagement.identity.domain.model.User;
import com.schoolmanagement.identity.domain.repository.PermissionRepository;
import com.schoolmanagement.shared.security.AuthenticatedUser;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * Builds the authenticated principal of a user: the union of the permissions of all their roles.
 * A user without a school whose roles grant SYSTEM_ADMINISTRATION is a Super Administrator and
 * receives every permission code.
 */
@Service
public class PermissionResolver {

    public static final String SYSTEM_ADMINISTRATION = "SYSTEM_ADMINISTRATION";

    private final PermissionRepository permissions;

    public PermissionResolver(PermissionRepository permissions) {
        this.permissions = permissions;
    }

    public AuthenticatedUser resolve(User user) {
        Set<String> codes = user.permissionCodes();
        boolean superAdministrator = user.isSuperAdministratorCandidate() && codes.contains(SYSTEM_ADMINISTRATION);
        if (superAdministrator) {
            codes = permissions.findAllCodes();
        }
        return new AuthenticatedUser(user.getId(), user.getUsername(), user.getSchoolId(), user.roleNames(), codes,
                superAdministrator);
    }
}
