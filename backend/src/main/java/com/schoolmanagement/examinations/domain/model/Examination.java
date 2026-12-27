package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * An examination of a term (midterm, terminal, annual, mock) with its fee clearance rules. Examination numbers are
 * issued while it is REGISTRATION_OPEN or IN_PROGRESS. Issuing locks this row (SELECT ... FOR UPDATE).
 */
@Entity
@Table(schema = "examinations", name = "examinations")
@AttributeOverride(name = "id", column = @Column(name = "examination_id"))
@AuditedEntity
@Getter
public class Examination extends TenantOwnedEntity {

    @Column(name = "academic_year_id", nullable = false, updatable = false)
    private UUID academicYearId;

    @Column(name = "term_id", nullable = false, updatable = false)
    private UUID termId;

    @Column(name = "assessment_type_id")
    private UUID assessmentTypeId;

    @Column(name = "examination_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "examination_type", nullable = false)
    private ExaminationType type;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ExaminationStatus status;

    @OneToMany(mappedBy = "examination", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ExaminationClearanceRule> clearanceRules = new LinkedHashSet<>();

    protected Examination() {
    }

    public Examination(UUID academicYearId, UUID termId, String name, ExaminationType type, LocalDate startDate,
                       LocalDate endDate) {
        this.academicYearId = Objects.requireNonNull(academicYearId);
        this.termId = Objects.requireNonNull(termId);
        this.status = ExaminationStatus.PLANNED;
        update(name, type, startDate, endDate);
    }

    public void update(String newName, ExaminationType newType, LocalDate start, LocalDate end) {
        if (status.ordinal() > ExaminationStatus.IN_PROGRESS.ordinal()) {
            throw new BusinessRuleViolationException("EXAMINATION_LOCKED", "A finished examination cannot be changed.");
        }
        if (newName == null || newName.isBlank() || newName.trim().length() > 150) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "The examination name is required (max 150 characters).");
        }
        if (newType == null) {
            throw new BusinessRuleViolationException("TYPE_REQUIRED", "Choose the examination type.");
        }
        if (start != null && end != null && end.isBefore(start)) {
            throw new BusinessRuleViolationException("INVALID_DATES", "The end date cannot be before the start date.");
        }
        this.name = newName.trim();
        this.type = newType;
        this.startDate = start;
        this.endDate = end;
    }

    /** Moves to the given status; only the next step of the life cycle is allowed. */
    public void moveTo(ExaminationStatus target) {
        if (target == null || target == status) {
            return;
        }
        if (target != status.next()) {
            throw new BusinessRuleViolationException("INVALID_STATUS_CHANGE",
                    "An examination in " + status + " can only move to " + status.next() + ".");
        }
        if (target == ExaminationStatus.RESULTS_PUBLISHED) {
            throw new BusinessRuleViolationException("USE_PUBLISH", "Results are published from the results screen after approval.");
        }
        if (target == ExaminationStatus.REGISTRATION_OPEN && clearanceRules.isEmpty()) {
            throw new BusinessRuleViolationException("NO_CLEARANCE_RULE", "Add a fee clearance rule before opening registration.");
        }
        this.status = target;
    }

    public boolean issuesNumbers() {
        return status.issuesNumbers();
    }

    /** Links the examination to the assessment type its papers count as (MIDTERM, TERMINAL ...). */
    public void linkAssessmentType(UUID typeId) {
        this.assessmentTypeId = Objects.requireNonNull(typeId);
    }

    /** Results can be computed while the examination is being sat or marked. */
    public boolean acceptsResults() {
        return status == ExaminationStatus.IN_PROGRESS || status == ExaminationStatus.MARKING;
    }

    /** Marks of its papers can be entered until results are published. */
    public boolean acceptsMarks() {
        return status.ordinal() < ExaminationStatus.RESULTS_PUBLISHED.ordinal();
    }

    /** MARKING → RESULTS_PUBLISHED, only through result publication. */
    public void resultsPublished() {
        if (status != ExaminationStatus.MARKING) {
            throw new BusinessRuleViolationException("EXAMINATION_NOT_MARKING",
                    "Move the examination to MARKING before publishing its results.");
        }
        this.status = ExaminationStatus.RESULTS_PUBLISHED;
    }

    public record RuleSpec(UUID gradeLevelId, BigDecimal minimumPercentPaid, boolean includeArrears) {
    }

    /** Replaces the clearance rules (one per grade level, plus at most one general rule). */
    public void replaceRules(Collection<RuleSpec> specs) {
        if (status.ordinal() > ExaminationStatus.IN_PROGRESS.ordinal()) {
            throw new BusinessRuleViolationException("EXAMINATION_LOCKED", "Clearance rules of a finished examination cannot change.");
        }
        Set<UUID> seen = new HashSet<>();
        boolean general = false;
        for (RuleSpec spec : specs) {
            if (spec.gradeLevelId() == null) {
                if (general) {
                    throw new BusinessRuleViolationException("DUPLICATE_RULE", "There can be only one general rule.");
                }
                general = true;
            } else if (!seen.add(spec.gradeLevelId())) {
                throw new BusinessRuleViolationException("DUPLICATE_RULE", "A grade level has two rules.");
            }
        }
        // keep existing rows for unchanged grade levels (unique constraint on examination + grade level)
        clearanceRules.removeIf(rule -> specs.stream().noneMatch(s -> Objects.equals(s.gradeLevelId(), rule.getGradeLevelId())));
        for (RuleSpec spec : specs) {
            Optional<ExaminationClearanceRule> existing = clearanceRules.stream()
                    .filter(r -> Objects.equals(r.getGradeLevelId(), spec.gradeLevelId())).findFirst();
            if (existing.isPresent()) {
                existing.get().change(spec.minimumPercentPaid(), spec.includeArrears());
            } else {
                clearanceRules.add(new ExaminationClearanceRule(this, spec.gradeLevelId(), spec.minimumPercentPaid(),
                        spec.includeArrears()));
            }
        }
    }

    /** The rule for a grade level: its own rule first, else the general one. */
    public Optional<ExaminationClearanceRule> ruleFor(UUID gradeLevelId) {
        return clearanceRules.stream().filter(r -> Objects.equals(r.getGradeLevelId(), gradeLevelId)).findFirst()
                .or(() -> clearanceRules.stream().filter(ExaminationClearanceRule::isGeneral).findFirst());
    }
}
