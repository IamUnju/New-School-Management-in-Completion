package com.schoolmanagement.academics.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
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

/** A teacher (hr.employees id) teaching a class subject for the whole year (term null) or one term. */
@Entity
@Table(schema = "academics", name = "teacher_assignments")
@AttributeOverride(name = "id", column = @Column(name = "assignment_id"))
@AuditedEntity
@Getter
public class TeacherAssignment extends BaseEntity implements SchoolScoped {

    public enum Status {
        ACTIVE,
        ENDED
    }

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_subject_id", nullable = false, updatable = false)
    private ClassSubject classSubject;

    @Column(name = "academic_year_id", nullable = false, updatable = false)
    private UUID academicYearId;

    @Column(name = "term_id", updatable = false)
    private UUID termId;

    @Column(name = "assigned_date", nullable = false, updatable = false)
    private LocalDate assignedDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    protected TeacherAssignment() {
    }

    public TeacherAssignment(UUID employeeId, ClassSubject classSubject, UUID termId, LocalDate assignedDate) {
        this.employeeId = employeeId;
        this.classSubject = classSubject;
        this.academicYearId = classSubject.getAcademicYearId();
        this.termId = termId;
        this.assignedDate = assignedDate;
        this.status = Status.ACTIVE;
    }

    public boolean isActive() {
        return status == Status.ACTIVE;
    }

    public void end() {
        this.status = Status.ENDED;
    }

    public void reactivate() {
        this.status = Status.ACTIVE;
    }

    @Override
    public UUID owningSchoolId() {
        return classSubject.getSubject().getSchoolId();
    }
}
