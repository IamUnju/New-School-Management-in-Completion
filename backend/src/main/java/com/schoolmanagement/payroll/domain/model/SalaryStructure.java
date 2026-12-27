package com.schoolmanagement.payroll.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** A set of components (with default amounts) shared by a group of employees, e.g. "Teaching staff". */
@Entity
@Table(schema = "payroll", name = "salary_structures")
@AttributeOverride(name = "id", column = @Column(name = "salary_structure_id"))
@AuditedEntity
@Getter
public class SalaryStructure extends TenantOwnedEntity {

    @Column(name = "structure_name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @OneToMany(mappedBy = "structure", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<StructureComponent> components = new LinkedHashSet<>();

    protected SalaryStructure() {
    }

    public SalaryStructure(String name, String description) {
        this.active = true;
        update(name, description, true);
    }

    public void update(String newName, String newDescription, boolean isActive) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 150) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "The structure name is required (max 150 characters).");
        }
        this.name = newName.trim();
        this.description = newDescription == null || newDescription.isBlank() ? null : newDescription.trim();
        this.active = isActive;
    }

    /** Sets the components and their default amounts (null = use the component's rate). */
    public void replaceComponents(Map<SalaryComponent, BigDecimal> wanted) {
        if (wanted.keySet().stream().anyMatch(SalaryComponent::isBasic)) {
            throw new BusinessRuleViolationException("BASIC_PER_EMPLOYEE", "Basic salary is set per employee, not in the structure.");
        }
        components.removeIf(c -> !wanted.containsKey(c.getComponent()));
        wanted.forEach((component, amount) -> {
            if (amount != null && amount.signum() < 0) {
                throw new BusinessRuleViolationException("INVALID_AMOUNT", "Amounts cannot be negative.");
            }
            Optional<StructureComponent> existing = components.stream().filter(c -> c.getComponent().equals(component)).findFirst();
            if (existing.isPresent()) {
                existing.get().change(amount);
            } else {
                components.add(new StructureComponent(this, component, amount));
            }
        });
    }
}
