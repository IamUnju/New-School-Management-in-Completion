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
import java.util.UUID;

/** Weight of an assessment type for one education level (Baby Class and O-Level weigh tests differently). */
@Entity
@Table(schema = "examinations", name = "assessment_weights")
@AttributeOverride(name = "id", column = @Column(name = "assessment_weight_id"))
@Getter
public class AssessmentWeight extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_type_id", nullable = false, updatable = false)
    private AssessmentType assessmentType;

    @Column(name = "level_id", nullable = false, updatable = false)
    private UUID levelId;

    @Column(name = "weight_percentage", nullable = false)
    private BigDecimal weightPercentage;

    protected AssessmentWeight() {
    }

    AssessmentWeight(AssessmentType assessmentType, UUID levelId, BigDecimal weightPercentage) {
        this.assessmentType = assessmentType;
        this.levelId = levelId;
        this.weightPercentage = weightPercentage;
    }

    void change(BigDecimal weight) {
        this.weightPercentage = weight;
    }
}
