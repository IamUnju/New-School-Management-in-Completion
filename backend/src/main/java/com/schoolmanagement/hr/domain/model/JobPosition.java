package com.schoolmanagement.hr.domain.model;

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

@Entity
@Table(schema = "hr", name = "job_positions")
@AttributeOverride(name = "id", column = @Column(name = "position_id"))
@AuditedEntity
@Getter
public class JobPosition extends TenantOwnedEntity {

    @Column(name = "position_name", nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    protected JobPosition() {
    }

    public JobPosition(String name, Department department) {
        update(name, department);
    }

    public void update(String newName, Department newDepartment) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 100) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "A position name of up to 100 characters is required.");
        }
        this.name = newName.trim();
        this.department = newDepartment;
    }
}
