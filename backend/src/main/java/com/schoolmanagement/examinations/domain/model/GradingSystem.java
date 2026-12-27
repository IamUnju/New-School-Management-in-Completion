package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.examinations.domain.service.GradingScheme;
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
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * How one education level of a school is graded: percentage bands (or competency grades), points, divisions from the
 * best N subjects, and whether positions are given. Nothing about grades is hardcoded: everything is in these rows.
 */
@Entity
@Table(schema = "examinations", name = "grading_systems")
@AttributeOverride(name = "id", column = @Column(name = "grading_system_id"))
@AuditedEntity
@Getter
public class GradingSystem extends TenantOwnedEntity {

    @Column(name = "level_id", nullable = false, updatable = false)
    private UUID levelId;

    @Column(name = "system_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "grading_type", nullable = false)
    private GradingType gradingType;

    @Column(name = "best_n_subjects")
    private Short bestNSubjects;

    @Column(name = "uses_positions", nullable = false)
    private boolean usesPositions;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @OneToMany(mappedBy = "gradingSystem", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<GradeScale> gradeScales = new LinkedHashSet<>();

    @OneToMany(mappedBy = "gradingSystem", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<DivisionScale> divisionScales = new LinkedHashSet<>();

    protected GradingSystem() {
    }

    public GradingSystem(UUID levelId, String name, GradingType gradingType) {
        this.levelId = Objects.requireNonNull(levelId);
        this.gradingType = Objects.requireNonNull(gradingType);
        this.active = true;
        this.usesPositions = gradingType == GradingType.PERCENTAGE;
        rename(name);
    }

    public void rename(String newName) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 150) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "The grading system name is required (max 150 characters).");
        }
        this.name = newName.trim();
    }

    public void configure(String newName, Integer bestN, boolean positions) {
        rename(newName);
        if (bestN != null && (bestN < 1 || bestN > 20)) {
            throw new BusinessRuleViolationException("INVALID_BEST_N", "Best N subjects must be between 1 and 20.");
        }
        if (gradingType == GradingType.COMPETENCY && (bestN != null || positions)) {
            throw new BusinessRuleViolationException("COMPETENCY_NO_RANKING",
                    "Competency grading has no divisions or positions.");
        }
        this.bestNSubjects = bestN == null ? null : bestN.shortValue();
        this.usesPositions = positions;
    }

    public record ScaleSpec(BigDecimal minimumPercentage, BigDecimal maximumPercentage, String grade, BigDecimal points,
                            String remarks) {
    }

    public record DivisionSpec(String division, BigDecimal minimumPoints, BigDecimal maximumPoints) {
    }

    /**
     * Replaces the grade bands and divisions after checking them as a whole (see {@link GradingScheme#validate}).
     * For a stored system use {@link #validateScales}, {@link #clearScales}, flush, then {@link #addScales}: the unique
     * (system, grade) key needs the old rows deleted before the new ones are inserted.
     */
    public void replaceScales(List<ScaleSpec> scales, List<DivisionSpec> divisions) {
        validateScales(scales, divisions);
        clearScales();
        addScales(scales, divisions);
    }

    public void clearScales() {
        gradeScales.clear();
        divisionScales.clear();
    }

    public void addScales(List<ScaleSpec> scales, List<DivisionSpec> divisions) {
        for (ScaleSpec s : scales) {
            gradeScales.add(new GradeScale(this, s.minimumPercentage(), s.maximumPercentage(), s.grade().trim(), s.points(),
                    s.remarks()));
        }
        for (DivisionSpec d : divisions) {
            divisionScales.add(new DivisionScale(this, d.division().trim(), d.minimumPoints(), d.maximumPoints()));
        }
    }

    public void validateScales(List<ScaleSpec> scales, List<DivisionSpec> divisions) {
        GradingScheme candidate = new GradingScheme(gradingType,
                scales.stream().map(s -> new GradingScheme.Band(s.minimumPercentage(), s.maximumPercentage(),
                        s.grade() == null ? null : s.grade().trim(), s.points(), s.remarks())).toList(),
                divisions.stream().map(d -> new GradingScheme.DivisionBand(d.division() == null ? null : d.division().trim(),
                        d.minimumPoints(), d.maximumPoints())).toList(),
                bestNSubjects == null ? null : bestNSubjects.intValue(), usesPositions);
        candidate.validate();
    }

    /** The grading rules as a pure value object for the calculators. */
    public GradingScheme scheme() {
        return new GradingScheme(gradingType,
                gradeScales.stream()
                        .sorted(Comparator.comparing(GradeScale::getMinimumPercentage, Comparator.nullsLast(Comparator.reverseOrder()))
                                .thenComparing(GradeScale::getPoints, Comparator.nullsLast(Comparator.reverseOrder())))
                        .map(g -> new GradingScheme.Band(g.getMinimumPercentage(), g.getMaximumPercentage(), g.getGrade(),
                                g.getPoints(), g.getRemarks()))
                        .toList(),
                divisionScales.stream().sorted(Comparator.comparing(DivisionScale::getMinimumPoints))
                        .map(d -> new GradingScheme.DivisionBand(d.getDivision(), d.getMinimumPoints(), d.getMaximumPoints()))
                        .toList(),
                bestNSubjects == null ? null : bestNSubjects.intValue(), usesPositions);
    }
}
