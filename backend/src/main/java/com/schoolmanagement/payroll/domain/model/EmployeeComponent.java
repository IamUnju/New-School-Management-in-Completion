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
import java.util.UUID;

/**
 * A component of one employee only (HESLB for a loan beneficiary, a salary advance, a special allowance), or an
 * employee's own amount for a structure component. {@code amount} null = the component's rate. Audited.
 */
@Entity
@Table(schema = "payroll", name = "employee_components")
@AttributeOverride(name = "id", column = @Column(name = "employee_component_id"))
@AuditedEntity
@Getter
public class EmployeeComponent extends TenantOwnedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "component_id", nullable = false, updatable = false)
    private SalaryComponent component;

    @Column(name = "amount")
    private BigDecimal amount;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "note")
    private String note;

    protected EmployeeComponent() {
    }

    public EmployeeComponent(UUID employeeId, SalaryComponent component, BigDecimal amount, LocalDate from, LocalDate to,
                             String note) {
        if (component.isBasic()) {
            throw new BusinessRuleViolationException("BASIC_PER_ASSIGNMENT", "Change the basic salary through the salary assignment.");
        }
        if (component.getCalculation() == CalculationType.TAX_TABLE) {
            throw new BusinessRuleViolationException("STATUTORY_FOR_ALL", "Tax applies through the salary structure, not per employee.");
        }
        if (amount == null && component.getCalculation() == CalculationType.FIXED && component.getType() != ComponentType.EARNING
                && component.getRates().stream().allMatch(r -> r.getFixedAmount().signum() == 0)) {
            throw new BusinessRuleViolationException("AMOUNT_REQUIRED", "Give the amount for " + component.getName() + ".");
        }
        if (amount != null && amount.signum() < 0) {
            throw new BusinessRuleViolationException("INVALID_AMOUNT", "Amounts cannot be negative.");
        }
        if (from == null || (to != null && to.isBefore(from))) {
            throw new BusinessRuleViolationException("INVALID_DATES", "Give a start date, and an end date on or after it.");
        }
        this.employeeId = employeeId;
        this.component = component;
        this.amount = amount;
        this.effectiveFrom = from;
        this.effectiveTo = to;
        this.note = note == null || note.isBlank() ? null : note.trim();
    }

    public void endOn(LocalDate date) {
        if (date.isBefore(effectiveFrom)) {
            throw new BusinessRuleViolationException("INVALID_DATES", "It cannot end before it starts.");
        }
        this.effectiveTo = date;
    }

    public boolean validOn(LocalDate date) {
        return !date.isBefore(effectiveFrom) && (effectiveTo == null || !date.isAfter(effectiveTo));
    }
}
