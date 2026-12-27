package com.schoolmanagement.academics.domain.model;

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

/** A subject taught at the school (Kiswahili, Basic Mathematics, Physics ...). */
@Entity
@Table(schema = "academics", name = "subjects")
@AttributeOverride(name = "id", column = @Column(name = "subject_id"))
@AuditedEntity
@Getter
public class Subject extends TenantOwnedEntity {

    @Column(name = "subject_code", nullable = false)
    private String code;

    @Column(name = "subject_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_category")
    private SubjectCategory category;

    @Column(name = "description")
    private String description;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected Subject() {
    }

    public Subject(String code, String name, SubjectCategory category, String description) {
        this.active = true;
        update(code, name, category, description);
    }

    public static String normalizeCode(String code) {
        String normalized = code == null ? "" : code.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_/-]", "");
        if (normalized.isEmpty() || normalized.length() > 30) {
            throw new BusinessRuleViolationException("SUBJECT_CODE", "Subject codes are 1–30 letters or digits.");
        }
        return normalized;
    }

    public void update(String newCode, String newName, SubjectCategory newCategory, String newDescription) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 150) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "A subject name of up to 150 characters is required.");
        }
        this.code = normalizeCode(newCode);
        this.name = newName.trim();
        this.category = newCategory;
        this.description = newDescription == null || newDescription.isBlank() ? null : newDescription.trim();
    }

    public void setActive(boolean value) {
        this.active = value;
    }
}
