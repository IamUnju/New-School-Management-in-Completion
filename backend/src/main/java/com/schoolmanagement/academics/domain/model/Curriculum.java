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

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** A curriculum (e.g. the national curriculum) covering education levels, with subjects per grade level. */
@Entity
@Table(schema = "academics", name = "curriculums")
@AttributeOverride(name = "id", column = @Column(name = "curriculum_id"))
@AuditedEntity
@Getter
public class Curriculum extends TenantOwnedEntity {

    @Column(name = "curriculum_name", nullable = false)
    private String name;

    @Column(name = "curriculum_code", nullable = false)
    private String code;

    @Column(name = "description")
    private String description;

    @OneToMany(mappedBy = "curriculum", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<CurriculumLevel> levels = new LinkedHashSet<>();

    @OneToMany(mappedBy = "curriculum", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<CurriculumSubject> subjects = new LinkedHashSet<>();

    protected Curriculum() {
    }

    public Curriculum(String code, String name, String description) {
        update(code, name, description);
    }

    public void update(String newCode, String newName, String newDescription) {
        String normalized = newCode == null ? "" : newCode.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_-]", "");
        if (normalized.isEmpty() || normalized.length() > 30) {
            throw new BusinessRuleViolationException("CURRICULUM_CODE", "Curriculum codes are 1–30 letters or digits.");
        }
        if (newName == null || newName.isBlank() || newName.trim().length() > 150) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "A curriculum name of up to 150 characters is required.");
        }
        this.code = normalized;
        this.name = newName.trim();
        this.description = newDescription == null || newDescription.isBlank() ? null : newDescription.trim();
    }

    public boolean coversLevel(UUID levelId) {
        return levels.stream().anyMatch(l -> l.getLevelId().equals(levelId));
    }

    public void addLevel(UUID levelId) {
        if (!coversLevel(levelId)) {
            levels.add(new CurriculumLevel(this, levelId));
        }
    }

    public void removeLevel(UUID levelId) {
        levels.removeIf(l -> l.getLevelId().equals(levelId));
    }

    public Optional<CurriculumSubject> subjectFor(UUID gradeLevelId, Subject subject) {
        return subjects.stream().filter(cs -> cs.getGradeLevelId().equals(gradeLevelId) && cs.getSubject().equals(subject))
                .findFirst();
    }

    public List<CurriculumSubject> subjectsOfGrade(UUID gradeLevelId) {
        return subjects.stream().filter(cs -> cs.getGradeLevelId().equals(gradeLevelId)).toList();
    }

    /** Adds or updates a subject of a grade level (the grade's education level must be covered). */
    public CurriculumSubject putSubject(UUID gradeLevelId, UUID gradeLevelsLevelId, Subject subject, boolean compulsory) {
        if (!coversLevel(gradeLevelsLevelId)) {
            throw new BusinessRuleViolationException("LEVEL_NOT_IN_CURRICULUM", "Add the education level to the curriculum first.");
        }
        Optional<CurriculumSubject> existing = subjectFor(gradeLevelId, subject);
        if (existing.isPresent()) {
            existing.get().changeCompulsory(compulsory);
            return existing.get();
        }
        CurriculumSubject created = new CurriculumSubject(this, gradeLevelId, subject, compulsory);
        subjects.add(created);
        return created;
    }

    public void removeSubject(UUID gradeLevelId, Subject subject) {
        subjects.removeIf(cs -> cs.getGradeLevelId().equals(gradeLevelId) && cs.getSubject().equals(subject));
    }
}
