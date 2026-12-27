package com.schoolmanagement.students;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Public API of the students module. All methods work on the current school (TenantContext). */
public interface StudentsApi {

    Optional<StudentSummary> findStudent(UUID studentId);

    /** Several students at once (lists, reports); unknown ids are left out. */
    List<StudentSummary> findStudents(java.util.Collection<UUID> studentIds);

    /** Students whose name or admission number contains the text (at most {@code limit}). */
    List<StudentSummary> searchStudents(String text, int limit);

    /** The student's enrollment for the academic year (any status). */
    Optional<EnrollmentSummary> findEnrollment(UUID studentId, UUID academicYearId);

    /** Every ACTIVE enrollment of the academic year (fee invoicing, examinations). */
    List<EnrollmentSummary> activeEnrollments(UUID academicYearId);

    /** ACTIVE enrollments of one class. */
    List<EnrollmentSummary> activeEnrollmentsOfClass(UUID classId);

    Optional<EnrollmentSummary> findEnrollmentById(UUID enrollmentId);

    /**
     * Sets (or clears, with null) the A-Level subject combination of an ACTIVE enrollment. The academics module
     * validates the combination before calling this.
     */
    void assignCombination(UUID enrollmentId, UUID combinationId);

    /** The guardian to contact (SMS) for a student. */
    Optional<GuardianContact> primaryContact(UUID studentId);

    /** {@link #primaryContact} for many students in one query (lists); students without a contact are absent. */
    java.util.Map<UUID, GuardianContact> primaryContacts(java.util.Collection<UUID> studentIds);

    /** Ids of the students linked to a parent's portal account. */
    List<UUID> studentIdsOfGuardianUser(UUID userId);

    /** The student linked to a student-portal login account. */
    Optional<StudentSummary> findStudentByUserId(UUID userId);

    /**
     * Attendance per student between two dates (inclusive): present = PRESENT + LATE, absent = ABSENT
     * (EXCUSED days count in neither). Students without records are absent from the map.
     */
    java.util.Map<UUID, AttendanceCount> attendanceCounts(java.util.Collection<UUID> studentIds, LocalDate from, LocalDate to);

    record AttendanceCount(int present, int absent) {
    }

    record StudentSummary(UUID id, String admissionNumber, String fullName, String gender, LocalDate dateOfBirth,
                          String status, UUID userId) {
    }

    record EnrollmentSummary(UUID enrollmentId, UUID studentId, UUID academicYearId, UUID classId, UUID combinationId,
                             boolean boarder, String status) {
    }

    record GuardianContact(UUID guardianId, String fullName, String phone, String email, UUID userId,
                           boolean feeResponsible) {
    }
}
