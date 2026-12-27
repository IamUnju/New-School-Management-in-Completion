package com.schoolmanagement.academics;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Public API of the academics module. All methods work on the current school. */
public interface AcademicsApi {

    Optional<SubjectSummary> findSubject(UUID subjectId);

    /** Every class subject of the academic year (active and inactive). */
    List<ClassSubjectSummary> classSubjectsOfYear(UUID academicYearId);

    Optional<ClassSubjectSummary> findClassSubject(UUID classSubjectId);

    /**
     * The teacher (hr employee id) of each class subject for a term: an active assignment for that term wins over a
     * whole-year assignment. Class subjects without a teacher are absent from the map.
     */
    Map<UUID, UUID> teachersOfClassSubjects(UUID academicYearId, UUID termId);

    /** Ownership rule: a teacher only works with class subjects assigned to them. */
    boolean isTeacherOfClassSubject(UUID employeeId, UUID classSubjectId);

    record SubjectSummary(UUID id, String code, String name, String category, boolean active) {
    }

    /** {@code heavy}: mathematics and science subjects, preferred in the morning. */
    record ClassSubjectSummary(UUID id, UUID classId, UUID academicYearId, UUID subjectId, String subjectCode,
                               String subjectName, String subjectCategory, int periodsPerWeek, int doublePeriods,
                               String requiresRoomType, boolean active) {
        public boolean heavy() {
            return "MATHEMATICS".equals(subjectCategory) || "SCIENCE".equals(subjectCategory);
        }
    }
}
