package com.schoolmanagement.identity.domain.service;

import com.schoolmanagement.identity.DefaultRole;
import com.schoolmanagement.identity.domain.model.Permission;
import com.schoolmanagement.identity.domain.model.Role;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.security.AuthenticatedUser;

import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Prevents privilege escalation:
 * <ul>
 *   <li>platform permissions (SYSTEM_*) are never part of a school role;</li>
 *   <li>a user can only grant permissions they hold themselves (Super Administrators hold all), except
 *       self-service portal permissions, which only open the holder's own data;</li>
 *   <li>a user cannot change their own roles.</li>
 * </ul>
 */
public final class RoleAssignmentPolicy {

    private RoleAssignmentPolicy() {
    }

    public static void checkGrantable(AuthenticatedUser actor, Collection<Permission> permissions) {
        Set<String> platform = permissions.stream()
                .filter(p -> DefaultRole.PLATFORM_MODULES.contains(p.getModuleName()))
                .map(Permission::getCode).collect(Collectors.toCollection(TreeSet::new));
        if (!platform.isEmpty()) {
            throw new BusinessRuleViolationException("PLATFORM_PERMISSION",
                    "Platform permissions cannot be granted to school roles: " + platform);
        }
        if (actor.superAdministrator()) {
            return;
        }
        Set<String> notHeld = permissions.stream().map(Permission::getCode)
                .filter(code -> !actor.permissions().contains(code))
                .filter(code -> !DefaultRole.SELF_SERVICE.contains(code))
                .collect(Collectors.toCollection(TreeSet::new));
        if (!notHeld.isEmpty()) {
            throw new BusinessRuleViolationException("PERMISSION_NOT_HELD",
                    "You cannot grant permissions you do not hold: " + notHeld);
        }
    }

    public static void checkAssignable(AuthenticatedUser actor, Collection<Role> roles) {
        for (Role role : roles) {
            if (role.isSystemRole()) {
                throw new BusinessRuleViolationException("SYSTEM_ROLE", "System roles cannot be assigned here.");
            }
            checkGrantable(actor, role.getPermissions());
        }
    }

    public static void checkNotSelf(AuthenticatedUser actor, java.util.UUID targetUserId, String what) {
        if (actor.userId().equals(targetUserId)) {
            throw new BusinessRuleViolationException("SELF_CHANGE", "You cannot " + what + " your own account.");
        }
    }
}
