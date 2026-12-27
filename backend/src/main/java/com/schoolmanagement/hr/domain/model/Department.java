package com.schoolmanagement.hr.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

@Entity
@Table(schema = "hr", name = "departments")
@AttributeOverride(name = "id", column = @Column(name = "department_id"))
@AuditedEntity
@Getter
public class Department extends TenantOwnedEntity {

    @Column(name = "department_name", nullable = false)
    private String name;

    protected Department() {
    }

    public Department(String name) {
        rename(name);
    }

    public void rename(String newName) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 100) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "A department name of up to 100 characters is required.");
        }
        this.name = newName.trim();
    }
}
