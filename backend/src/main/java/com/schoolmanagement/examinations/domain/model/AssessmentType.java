package com.schoolmanagement.examinations.domain.model;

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
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A kind of assessment (assignment, test, midterm, terminal ...) with its default weight and a weight per education
 * level. Main-examination types are sat with an examination number.
 */
@Entity
@Table(schema = "examinations", name = "assessment_types")
@AttributeOverride(name = "id", column = @Column(name = "assessment_type_id"))
@AuditedEntity
@Getter
public class AssessmentType extends TenantOwnedEntity {

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "code", nullable = false, updatable = false)
    private String code;

    @Column(name = "weight_percentage")
    private BigDecimal weightPercentage;

    @Column(name = "is_main_examination", nullable = false)
    private boolean mainExamination;

    @OneToMany(mappedBy = "assessmentType", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<AssessmentWeight> weights = new LinkedHashSet<>();

    protected AssessmentType() {
    }

    public AssessmentType(String code, String name, BigDecimal weightPercentage, boolean mainExamination) {
        if (code == null || !code.trim().matches("[A-Za-z0-9_]{2,30}")) {
            throw new BusinessRuleViolationException("INVALID_CODE", "The code must be 2–30 letters, digits or _.");
        }
        this.code = code.trim().toUpperCase(Locale.ROOT);
        update(name, weightPercentage, mainExamination);
    }

    public void update(String newName, BigDecimal weight, boolean main) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 100) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "The name is required (max 100 characters).");
        }
        checkWeight(weight);
        this.name = newName.trim();
        this.weightPercentage = weight;
        this.mainExamination = main;
    }

    /** Sets the weight per education level (null removes the level's own weight; the default then applies). */
    public void replaceWeights(Map<UUID, BigDecimal> byLevel) {
        weights.removeIf(w -> !byLevel.containsKey(w.getLevelId()) || byLevel.get(w.getLevelId()) == null);
        byLevel.forEach((levelId, weight) -> {
            if (weight == null) {
                return;
            }
            checkWeight(weight);
            Optional<AssessmentWeight> existing = weights.stream().filter(w -> w.getLevelId().equals(levelId)).findFirst();
            if (existing.isPresent()) {
                existing.get().change(weight);
            } else {
                weights.add(new AssessmentWeight(this, levelId, weight));
            }
        });
    }

    /** Weight for an education level: the level's own weight, else the default weight (may be null). */
    public BigDecimal weightFor(UUID levelId) {
        return weights.stream().filter(w -> w.getLevelId().equals(levelId)).map(AssessmentWeight::getWeightPercentage)
                .findFirst().orElse(weightPercentage);
    }

    private static void checkWeight(BigDecimal weight) {
        if (weight != null && (weight.signum() < 0 || weight.compareTo(new BigDecimal("100")) > 0)) {
            throw new BusinessRuleViolationException("INVALID_WEIGHT", "A weight must be between 0 and 100.");
        }
    }
}
