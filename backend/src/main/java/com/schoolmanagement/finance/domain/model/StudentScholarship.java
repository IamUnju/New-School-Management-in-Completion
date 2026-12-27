package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.util.UUID;

/** A scholarship awarded to a student for a period; applies to invoices of terms that start inside it. */
@Entity
@Table(schema = "finance", name = "student_scholarships")
@AttributeOverride(name = "id", column = @Column(name = "student_scholarship_id"))
@AuditedEntity
@Getter
public class StudentScholarship extends TenantOwnedEntity {

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "scholarship_id", nullable = false, updatable = false)
    private Scholarship scholarship;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    protected StudentScholarship() {
    }

    public StudentScholarship(UUID studentId, Scholarship scholarship, LocalDate from, LocalDate to) {
        if (from == null) {
            throw new BusinessRuleViolationException("EFFECTIVE_FROM_REQUIRED", "The start date is required.");
        }
        if (to != null && to.isBefore(from)) {
            throw new BusinessRuleViolationException("INVALID_DATES", "The end date cannot be before the start date.");
        }
        this.studentId = studentId;
        this.scholarship = scholarship;
        this.effectiveFrom = from;
        this.effectiveTo = to;
    }

    public boolean covers(LocalDate date) {
        return !date.isBefore(effectiveFrom) && (effectiveTo == null || !date.isAfter(effectiveTo));
    }

    public void end(LocalDate date) {
        if (date.isBefore(effectiveFrom)) {
            throw new BusinessRuleViolationException("INVALID_DATES", "The end date cannot be before the start date.");
        }
        this.effectiveTo = date;
    }
}
