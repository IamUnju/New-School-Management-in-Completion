package com.schoolmanagement.shared.security.authorization;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Portal authorization on endpoints that take a {@code studentId} parameter. The rule itself (which children belong to a
 * parent, which student a login is) is the students module's {@link OwnershipCheck} for target type
 * {@value #STUDENT}.
 */
public final class PortalAccess {

    public static final String STUDENT = "STUDENT";
    public static final String PARENT_PERMISSION = "PORTAL_PARENT_ACCESS";
    public static final String STUDENT_PERMISSION = "PORTAL_STUDENT_ACCESS";

    private PortalAccess() {
    }

    /** A parent of the student, or the student themself. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @PreAuthorize("hasPermission(#studentId, 'STUDENT', 'PORTAL_PARENT_ACCESS') "
            + "or hasPermission(#studentId, 'STUDENT', 'PORTAL_STUDENT_ACCESS')")
    public @interface ParentOrSelf {
    }

    /** Only a parent (guardian with a portal account) of the student, e.g. to pay fees. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @PreAuthorize("hasPermission(#studentId, 'STUDENT', 'PORTAL_PARENT_ACCESS')")
    public @interface Parent {
    }
}
