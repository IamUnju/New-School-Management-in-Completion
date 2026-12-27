package com.schoolmanagement.students.infrastructure.adapter;

import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.authorization.OwnershipCheck;
import com.schoolmanagement.shared.security.authorization.PortalAccess;
import com.schoolmanagement.students.domain.repository.StudentRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Record-level rule for students: a parent only reaches the children linked to their guardian record
 * (students.student_guardians), a student only themself. Staff permissions are school-wide; the tenant filter already
 * keeps them inside their own school. The repositories are tenant-filtered, so another school's student never matches.
 */
@Component
class StudentOwnershipCheck implements OwnershipCheck {

    private final StudentRepository students;

    StudentOwnershipCheck(StudentRepository students) {
        this.students = students;
    }

    @Override
    public String targetType() {
        return PortalAccess.STUDENT;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canAccess(AuthenticatedUser user, UUID studentId, String permission) {
        return switch (permission) {
            case PortalAccess.PARENT_PERMISSION -> students.isGuardianUserOf(studentId, user.userId());
            case PortalAccess.STUDENT_PERMISSION -> students.isStudentUser(studentId, user.userId());
            default -> true;
        };
    }
}
