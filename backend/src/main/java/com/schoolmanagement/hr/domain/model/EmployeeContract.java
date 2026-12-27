package com.schoolmanagement.hr.domain.model;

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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/** An employment contract. Audited (salaries are sensitive). Starting a new contract ends the active one. */
@Entity
@Table(schema = "hr", name = "employee_contracts")
@AttributeOverride(name = "id", column = @Column(name = "contract_id"))
@AuditedEntity
@Getter
public class EmployeeContract extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, updatable = false)
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(name = "contract_type", nullable = false)
    private ContractType type;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "basic_salary", nullable = false)
    private BigDecimal basicSalary;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ContractStatus status;

    @Column(name = "notes")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected EmployeeContract() {
    }

    public EmployeeContract(Employee employee, ContractType type, LocalDate start, LocalDate end, BigDecimal basic,
                            String notes, OffsetDateTime now) {
        this.employee = Objects.requireNonNull(employee);
        if (type == null || start == null) {
            throw new BusinessRuleViolationException("CONTRACT_REQUIRED", "Give the contract type and start date.");
        }
        if (end != null && end.isBefore(start)) {
            throw new BusinessRuleViolationException("INVALID_DATES", "The end date cannot be before the start date.");
        }
        if (type != ContractType.PERMANENT && end == null) {
            throw new BusinessRuleViolationException("END_DATE_REQUIRED", "A fixed-term contract needs an end date.");
        }
        if (basic == null || basic.signum() < 0) {
            throw new BusinessRuleViolationException("INVALID_SALARY", "The basic salary cannot be negative.");
        }
        this.type = type;
        this.startDate = start;
        this.endDate = end;
        this.basicSalary = basic;
        this.notes = notes == null || notes.isBlank() ? null : notes.trim();
        this.status = ContractStatus.ACTIVE;
        this.createdAt = now;
    }

    /** Ends the contract on a date (default: its own end date, or the given date). */
    public void end(LocalDate on, boolean terminated) {
        if (status != ContractStatus.ACTIVE) {
            throw new BusinessRuleViolationException("CONTRACT_NOT_ACTIVE", "Only an active contract can be ended.");
        }
        if (on != null) {
            if (on.isBefore(startDate)) {
                throw new BusinessRuleViolationException("INVALID_DATES", "A contract cannot end before it starts.");
            }
            this.endDate = on;
        }
        this.status = terminated ? ContractStatus.TERMINATED : ContractStatus.ENDED;
    }

    public boolean expiresWithin(LocalDate today, int days) {
        return status == ContractStatus.ACTIVE && endDate != null && !endDate.isAfter(today.plusDays(days));
    }

    @Override
    public UUID owningSchoolId() {
        return employee.getSchoolId();
    }
}
