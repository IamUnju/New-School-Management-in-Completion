package com.schoolmanagement.core.domain.model;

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

/** A term of an academic year. Changed only through its {@link AcademicYear} (which enforces the rules). */
@Entity
@Table(schema = "core", name = "academic_terms")
@AttributeOverride(name = "id", column = @Column(name = "term_id"))
@AuditedEntity
@Getter
public class AcademicTerm extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false, updatable = false)
    private AcademicYear academicYear;

    @Column(name = "term_name", nullable = false)
    private String name;

    @Column(name = "term_number", nullable = false)
    private short termNumber;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CalendarStatus status;

    protected AcademicTerm() {
    }

    AcademicTerm(AcademicYear academicYear, String name, int termNumber, LocalDate startDate, LocalDate endDate) {
        this.academicYear = academicYear;
        this.status = CalendarStatus.PLANNED;
        reschedule(name, termNumber, startDate, endDate);
    }

    void reschedule(String newName, int newNumber, LocalDate newStart, LocalDate newEnd) {
        this.name = newName == null || newName.isBlank() ? "Term " + newNumber : newName.trim();
        this.termNumber = (short) newNumber;
        this.startDate = newStart;
        this.endDate = newEnd;
    }

    void activate() {
        status = CalendarStatus.ACTIVE;
    }

    void close() {
        status = CalendarStatus.CLOSED;
    }

    public int getTermNumber() {
        return termNumber;
    }

    @Override
    public UUID owningSchoolId() {
        return academicYear.getSchoolId();
    }
}
