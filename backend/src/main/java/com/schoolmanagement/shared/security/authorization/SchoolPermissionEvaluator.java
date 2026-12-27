package com.schoolmanagement.shared.security.authorization;

import com.schoolmanagement.shared.security.AuthenticatedUser;
import org.springframework.security.access.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Permission evaluator for {@code hasPermission(...)} expressions. A request passes when the user
 * holds the permission code AND, for record-level checks, the module's {@link OwnershipCheck}
 * for the target type agrees. Unknown target types are denied (fail closed).
 */
@Component
public class SchoolPermissionEvaluator implements PermissionEvaluator {

    private final Map<String, OwnershipCheck> checks;

    public SchoolPermissionEvaluator(List<OwnershipCheck> checks) {
        this.checks = checks.stream().collect(Collectors.toUnmodifiableMap(OwnershipCheck::targetType, Function.identity()));
    }

    /** {@code hasPermission(null, 'PERMISSION_CODE')}: plain permission-code check. */
    @Override
    public boolean hasPermission(Authentication authentication, Object targetDomainObject, Object permission) {
        AuthenticatedUser user = userOf(authentication);
        return user != null && permission != null && user.hasPermission(permission.toString());
    }

    /** {@code hasPermission(#studentId, 'STUDENT', 'STUDENT_VIEW')}: permission plus ownership. */
    @Override
    public boolean hasPermission(Authentication authentication, Serializable targetId, String targetType, Object permission) {
        AuthenticatedUser user = userOf(authentication);
        if (user == null || permission == null || !user.hasPermission(permission.toString())) {
            return false;
        }
        if (user.superAdministrator()) {
            return true;
        }
        OwnershipCheck check = checks.get(targetType);
        if (check == null || targetId == null) {
            return false;
        }
        UUID id = targetId instanceof UUID uuid ? uuid : UUID.fromString(targetId.toString());
        return check.canAccess(user, id, permission.toString());
    }

    private static AuthenticatedUser userOf(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user ? user : null;
    }
}
