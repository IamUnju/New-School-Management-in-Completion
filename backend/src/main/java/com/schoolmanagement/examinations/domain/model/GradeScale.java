package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;

/** One grade band: percentage range (empty for competency grades), grade, points and remark. */
@Entity
@Table(schema = "examinations", name = "grade_scales")
@AttributeOverride(name = "id", column = @Column(name = "grade_scale_id"))
@Getter
public class GradeScale extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grading_system_id", nullable = false, updatable = false)
    private GradingSystem gradingSystem;

    @Column(name = "minimum_percentage")
    private BigDecimal minimumPercentage;

    @Column(name = "maximum_percentage")
    private BigDecimal maximumPercentage;

    @Column(name = "grade", nullable = false)
    private String grade;

    @Column(name = "points")
    private BigDecimal points;

    @Column(name = "remarks")
    private String remarks;

    protected GradeScale() {
    }

    GradeScale(GradingSystem gradingSystem, BigDecimal minimumPercentage, BigDecimal maximumPercentage, String grade,
               BigDecimal points, String remarks) {
        this.gradingSystem = gradingSystem;
        this.minimumPercentage = minimumPercentage;
        this.maximumPercentage = maximumPercentage;
        this.grade = grade;
        this.points = points;
        this.remarks = remarks == null || remarks.isBlank() ? null : remarks.trim();
    }
}
