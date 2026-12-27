package com.schoolmanagement.students.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.SchoolScoped;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.util.UUID;

/**
 * One enrollment per student per academic year (never overwritten). Class and year are core ids.
 * A transfer between classes changes the class of the ACTIVE enrollment and is recorded in student_transfers.
 */
@Entity
@Table(schema = "students", name = "student_enrollments")
@AttributeOverride(name = "id", column = @Column(name = "enrollment_id"))
@AuditedEntity
@Getter
public class StudentEnrollment extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Column(name = "academic_year_id", nullable = false, updatable = false)
    private UUID academicYearId;

    @Column(name = "class_id", nullable = false)
    private UUID classId;

    /** academics.subject_combinations id for A-Level students (set once the academics module exists). */
    @Column(name = "combination_id")
    private UUID combinationId;

    @Column(name = "is_boarder", nullable = false)
    private boolean boarder;

    @Column(name = "enrollment_date", nullable = false)
    private LocalDate enrollmentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private EnrollmentStatus status;

    protected StudentEnrollment() {
    }

    public StudentEnrollment(Student student, UUID academicYearId, UUID classId, boolean boarder, LocalDate enrollmentDate) {
        this.student = student;
        this.academicYearId = academicYearId;
        this.classId = classId;
        this.boarder = boarder;
        this.enrollmentDate = enrollmentDate;
        this.status = EnrollmentStatus.ACTIVE;
    }

    public boolean isActive() {
        return status == EnrollmentStatus.ACTIVE;
    }

    public void moveToClass(UUID newClassId) {
        requireActive();
        if (newClassId.equals(classId)) {
            throw new BusinessRuleViolationException("SAME_CLASS", "The student is already in this class.");
        }
        this.classId = newClassId;
    }

    public void assignCombination(UUID newCombinationId) {
        requireActive();
        this.combinationId = newCombinationId;
    }

    public void changeBoarding(boolean newBoarder) {
        this.boarder = newBoarder;
    }

    /** Closes the year's enrollment with its outcome (PROMOTED, REPEATED, GRADUATED, TRANSFERRED, WITHDRAWN). */
    public void close(EnrollmentStatus outcome) {
        if (outcome == EnrollmentStatus.ACTIVE) {
            throw new IllegalArgumentException("Use a closing status");
        }
        requireActive();
        this.status = outcome;
    }

    /** Re-opens an enrollment closed as WITHDRAWN or TRANSFERRED (re-admission in the same year). */
    public void reopen() {
        this.status = EnrollmentStatus.ACTIVE;
    }

    private void requireActive() {
        if (!isActive()) {
            throw new BusinessRuleViolationException("ENROLLMENT_CLOSED", "This enrollment is already closed ("
                    + status.name().toLowerCase() + ").");
        }
    }

    @Override
    public UUID owningSchoolId() {
        return student.getSchoolId();
    }
}
