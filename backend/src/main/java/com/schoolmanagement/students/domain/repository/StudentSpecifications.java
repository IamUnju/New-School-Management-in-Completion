package com.schoolmanagement.students.domain.repository;

import com.schoolmanagement.students.domain.model.EnrollmentStatus;
import com.schoolmanagement.students.domain.model.Gender;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import com.schoolmanagement.students.domain.model.StudentStatus;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collection;
import java.util.Locale;
import java.util.UUID;

/** Composable filters for the student list (the tenant filter is applied on top automatically). */
public final class StudentSpecifications {

    private StudentSpecifications() {
    }

    /** Matches first, middle or last name, "first last", or admission number (case-insensitive, contains). */
    public static Specification<Student> matches(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String like = "%" + query.trim().toLowerCase(Locale.ROOT).replace("%", "\\%").replace("_", "\\_") + "%";
        return (root, cq, cb) -> cb.or(
                cb.like(cb.lower(root.get("firstName")), like, '\\'),
                cb.like(cb.lower(root.get("middleName")), like, '\\'),
                cb.like(cb.lower(root.get("lastName")), like, '\\'),
                cb.like(cb.lower(root.get("admissionNumber")), like, '\\'),
                cb.like(cb.lower(cb.concat(cb.concat(root.get("firstName"), " "), root.get("lastName"))), like, '\\'));
    }

    public static Specification<Student> hasStatus(StudentStatus status) {
        return status == null ? null : (root, cq, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Student> hasGender(Gender gender) {
        return gender == null ? null : (root, cq, cb) -> cb.equal(root.get("gender"), gender);
    }

    /** Has an enrollment in the year (optionally restricted to some classes and to active enrollments). */
    public static Specification<Student> enrolledIn(UUID academicYearId, Collection<UUID> classIds, boolean activeOnly) {
        if (academicYearId == null && (classIds == null || classIds.isEmpty())) {
            return null;
        }
        return (root, cq, cb) -> {
            Subquery<UUID> enrollment = cq.subquery(UUID.class);
            var e = enrollment.from(StudentEnrollment.class);
            var predicate = cb.equal(e.get("student"), root);
            if (academicYearId != null) {
                predicate = cb.and(predicate, cb.equal(e.get("academicYearId"), academicYearId));
            }
            if (classIds != null && !classIds.isEmpty()) {
                predicate = cb.and(predicate, e.get("classId").in(classIds));
            }
            if (activeOnly) {
                predicate = cb.and(predicate, cb.equal(e.get("status"), EnrollmentStatus.ACTIVE));
            }
            return cb.exists(enrollment.select(e.get("id")).where(predicate));
        };
    }
}
