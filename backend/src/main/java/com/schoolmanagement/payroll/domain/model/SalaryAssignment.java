package com.schoolmanagement.payroll.domain.model;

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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** An employee's basic salary and structure from a date (the previous assignment ends the day before). Audited. */
@Entity
@Table(schema = "payroll", name = "employee_salary_assignments")
@AttributeOverride(name = "id", column = @Column(name = "assignment_id"))
@AuditedEntity
@Getter
public class SalaryAssignment extends TenantOwnedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "salary_structure_id", nullable = false)
    private SalaryStructure structure;

    @Column(name = "basic_salary", nullable = false)
    private BigDecimal basicSalary;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    protected SalaryAssignment() {
    }

    public SalaryAssignment(UUID employeeId, SalaryStructure structure, BigDecimal basic, LocalDate from) {
        if (basic == null || basic.signum() < 0) {
            throw new BusinessRuleViolationException("INVALID_SALARY", "The basic salary cannot be negative.");
        }
        if (from == null) {
            throw new BusinessRuleViolationException("DATE_REQUIRED", "Give the date the salary applies from.");
        }
        if (!structure.isActive()) {
            throw new BusinessRuleViolationException("STRUCTURE_INACTIVE", "This salary structure is no longer used.");
        }
        this.employeeId = Objects.requireNonNull(employeeId);
        this.structure = structure;
        this.basicSalary = basic;
        this.effectiveFrom = from;
    }

    public void endOn(LocalDate date) {
        if (date.isBefore(effectiveFrom)) {
            throw new BusinessRuleViolationException("ASSIGNMENT_OVERLAP",
                    "The new salary must start after the current one (" + effectiveFrom + ").");
        }
        this.effectiveTo = date;
    }

    /** Valid on some day of the period. */
    public boolean overlaps(LocalDate from, LocalDate to) {
        return !effectiveFrom.isAfter(to) && (effectiveTo == null || !effectiveTo.isBefore(from));
    }
}
