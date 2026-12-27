package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.domain.exception.StudentNotFoundException;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.repository.StudentRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Loads students through the tenant-filtered repository. Child records (enrollments, documents, ...)
 * are only ever reached after the student was loaded here, so another school's ids give 404.
 */
@Component
public class StudentAccess {

    private final StudentRepository students;

    StudentAccess(StudentRepository students) {
        this.students = students;
    }

    public Student require(UUID studentId) {
        return students.findWithGuardians(studentId).orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    public UUID schoolId() {
        return TenantContext.requireSchoolId();
    }
}
