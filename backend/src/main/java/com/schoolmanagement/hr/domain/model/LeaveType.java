package com.schoolmanagement.hr.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

/** A kind of leave with its yearly entitlement in working days; unpaid leave reduces pay. */
@Entity
@Table(schema = "hr", name = "employee_leave_types")
@AttributeOverride(name = "id", column = @Column(name = "leave_type_id"))
@AuditedEntity
@Getter
public class LeaveType extends TenantOwnedEntity {

    @Column(name = "leave_name", nullable = false)
    private String name;

    @Column(name = "annual_days", nullable = false)
    private short annualDays;

    @Column(name = "is_paid", nullable = false)
    private boolean paid;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected LeaveType() {
    }

    public LeaveType(String name, int annualDays, boolean paid) {
        this.active = true;
        update(name, annualDays, paid, true);
    }

    public void update(String newName, int days, boolean isPaid, boolean isActive) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 100) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "The leave name is required (max 100 characters).");
        }
        if (days < 0 || days > 366) {
            throw new BusinessRuleViolationException("INVALID_DAYS", "Days per year must be between 0 and 366.");
        }
        this.name = newName.trim();
        this.annualDays = (short) days;
        this.paid = isPaid;
        this.active = isActive;
    }
}
