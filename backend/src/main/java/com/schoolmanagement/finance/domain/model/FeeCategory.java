package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.Locale;

/** A kind of fee: Tuition, Boarding, Transport, Meals ... */
@Entity
@Table(schema = "finance", name = "fee_categories")
@AttributeOverride(name = "id", column = @Column(name = "category_id"))
@AuditedEntity
@Getter
public class FeeCategory extends TenantOwnedEntity {

    @Column(name = "category_name", nullable = false)
    private String name;

    @Column(name = "category_code", nullable = false)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "applies_to", nullable = false)
    private AppliesTo appliesTo;

    protected FeeCategory() {
    }

    public FeeCategory(String name, String code, AppliesTo appliesTo) {
        update(name, code, appliesTo);
    }

    public void update(String newName, String newCode, AppliesTo newAppliesTo) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 100) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "The fee category name is required (max 100 characters).");
        }
        String normalizedCode = newCode == null ? "" : newCode.trim().toUpperCase(Locale.ROOT);
        if (!normalizedCode.matches("[A-Z0-9_]{2,30}")) {
            throw new BusinessRuleViolationException("INVALID_CODE",
                    "The code must be 2–30 letters, digits or underscores (e.g. TUITION).");
        }
        this.name = newName.trim();
        this.code = normalizedCode;
        this.appliesTo = newAppliesTo == null ? AppliesTo.ALL : newAppliesTo;
    }
}
