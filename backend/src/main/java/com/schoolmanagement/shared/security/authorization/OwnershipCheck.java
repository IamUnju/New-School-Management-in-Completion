package com.schoolmanagement.shared.security.authorization;

import com.schoolmanagement.shared.security.AuthenticatedUser;

import java.util.UUID;

/**
 * Record-level ownership rule contributed by a module, e.g. "a parent may only see their own
 * children" (target type STUDENT) or "a teacher may only work with their class subjects"
 * (target type CLASS_SUBJECT). Used from {@code @PreAuthorize("hasPermission(#id, 'STUDENT', 'STUDENT_VIEW')")}.
 */
public interface OwnershipCheck {

    /** The target type this check handles, e.g. "STUDENT". */
    String targetType();

    /**
     * Returns true when the user may perform {@code permission} on the record. Called only after the
     * user is known to hold the permission code itself.
     */
    boolean canAccess(AuthenticatedUser user, UUID targetId, String permission);
}
