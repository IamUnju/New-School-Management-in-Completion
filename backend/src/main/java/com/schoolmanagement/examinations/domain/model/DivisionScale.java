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

/** A division (I, II, III, IV, 0) by total points of the best N subjects. */
@Entity
@Table(schema = "examinations", name = "division_scales")
@AttributeOverride(name = "id", column = @Column(name = "division_scale_id"))
@Getter
public class DivisionScale extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grading_system_id", nullable = false, updatable = false)
    private GradingSystem gradingSystem;

    @Column(name = "division", nullable = false)
    private String division;

    @Column(name = "minimum_points", nullable = false)
    private BigDecimal minimumPoints;

    @Column(name = "maximum_points", nullable = false)
    private BigDecimal maximumPoints;

    protected DivisionScale() {
    }

    DivisionScale(GradingSystem gradingSystem, String division, BigDecimal minimumPoints, BigDecimal maximumPoints) {
        this.gradingSystem = gradingSystem;
        this.division = division;
        this.minimumPoints = minimumPoints;
        this.maximumPoints = maximumPoints;
    }
}
