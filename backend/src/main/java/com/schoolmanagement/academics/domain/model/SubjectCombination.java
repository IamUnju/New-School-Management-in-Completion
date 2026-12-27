package com.schoolmanagement.academics.domain.model;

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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** An A-Level subject combination such as PCM (Physics, Chemistry, Advanced Mathematics). */
@Entity
@Table(schema = "academics", name = "subject_combinations")
@AttributeOverride(name = "id", column = @Column(name = "combination_id"))
@AuditedEntity
@Getter
public class SubjectCombination extends TenantOwnedEntity {

    @Column(name = "combination_code", nullable = false)
    private String code;

    @Column(name = "combination_name")
    private String name;

    /** core.education_levels id. */
    @Column(name = "level_id", nullable = false)
    private UUID levelId;

    @OneToMany(mappedBy = "combination", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CombinationSubject> subjects = new ArrayList<>();

    protected SubjectCombination() {
    }

    public SubjectCombination(String code, String name, UUID levelId) {
        this.levelId = levelId;
        update(code, name);
    }

    public void update(String newCode, String newName) {
        String normalized = newCode == null ? "" : newCode.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (normalized.isEmpty() || normalized.length() > 20) {
            throw new BusinessRuleViolationException("COMBINATION_CODE", "Combination codes are 1–20 letters or digits.");
        }
        this.code = normalized;
        this.name = newName == null || newName.isBlank() ? null : newName.trim();
    }

    /** Replaces the subjects. A combination needs at least two principal subjects. */
    public void replaceSubjects(Map<Subject, CombinationSubjectType> chosen) {
        long principals = chosen.values().stream().filter(t -> t == CombinationSubjectType.PRINCIPAL).count();
        if (principals < 2) {
            throw new BusinessRuleViolationException("COMBINATION_PRINCIPALS", "A combination needs at least two principal subjects.");
        }
        subjects.removeIf(existing -> !chosen.containsKey(existing.getSubject()));
        chosen.forEach((subject, type) -> subjects.stream().filter(cs -> cs.getSubject().equals(subject)).findFirst()
                .ifPresentOrElse(cs -> cs.changeType(type), () -> subjects.add(new CombinationSubject(this, subject, type))));
    }
}
