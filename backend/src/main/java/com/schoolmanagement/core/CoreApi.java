package com.schoolmanagement.core;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Public API of the core module. Methods other than {@link #findSchool} and {@link #activeSchoolIds}
 * work on the current school (TenantContext); jobs run them inside {@code TenantContext.runAsSchool}.
 */
public interface CoreApi {

    Optional<SchoolSummary> findSchool(UUID schoolId);

    /** Ids of all active schools, for scheduled jobs that iterate schools. */
    List<UUID> activeSchoolIds();

    Optional<AcademicYearSummary> currentAcademicYear();

    Optional<TermSummary> findTerm(UUID termId);

    Optional<TermSummary> activeTerm();

    /** Terms of an academic year of the current school, by term number. */
    List<TermSummary> termsOfYear(UUID academicYearId);

    /** All academic years of the current school, newest first. */
    List<AcademicYearSummary> academicYears();

    Optional<GradeLevelSummary> findGradeLevel(UUID gradeLevelId);

    /** Education levels of the current school (Pre-primary, Primary, O-Level, A-Level), in order. */
    List<EducationLevelSummary> educationLevels();

    record EducationLevelSummary(UUID id, String code, String name, int sequenceNumber) {
    }

    /** All grade levels of the current school in promotion order. */
    List<GradeLevelSummary> gradeLevelsInOrder();

    Optional<ClassSummary> findClass(UUID classId);

    Optional<AcademicYearSummary> findAcademicYear(UUID academicYearId);

    /** All classes of an academic year of the current school, in grade order then name. */
    List<ClassSummary> classesOfYear(UUID academicYearId);

    /** All classrooms of the current school (labs, halls ...), by code. */
    List<ClassroomSummary> classrooms();

    record ClassroomSummary(UUID id, String name, String code, String roomType, Integer capacity) {
    }

    record SchoolSummary(UUID id, String code, String name, String currencyCode, boolean active) {
    }

    record AcademicYearSummary(UUID id, String name, LocalDate startDate, LocalDate endDate, String status,
                               boolean current) {
    }

    record TermSummary(UUID id, UUID academicYearId, String academicYearName, String name, int termNumber,
                       LocalDate startDate, LocalDate endDate, String status) {
    }

    record GradeLevelSummary(UUID id, UUID levelId, String levelCode, String name, String code, int sequenceNumber) {
    }

    record ClassSummary(UUID id, String name, UUID academicYearId, UUID gradeLevelId, UUID streamId,
                        UUID classTeacherId, Integer capacity, String status) {
    }
}
