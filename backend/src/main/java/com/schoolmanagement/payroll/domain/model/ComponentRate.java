package com.schoolmanagement.payroll.domain.model;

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
import java.time.LocalDate;

/** An effective-dated rate of a component (for a tax table: one bracket). */
@Entity
@Table(schema = "payroll", name = "component_rates")
@AttributeOverride(name = "id", column = @Column(name = "rate_id"))
@Getter
public class ComponentRate extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "component_id", nullable = false, updatable = false)
    private SalaryComponent component;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "lower_bound")
    private BigDecimal lowerBound;

    @Column(name = "upper_bound")
    private BigDecimal upperBound;

    @Column(name = "fixed_amount", nullable = false)
    private BigDecimal fixedAmount;

    @Column(name = "rate_percent", nullable = false)
    private BigDecimal ratePercent;

    protected ComponentRate() {
    }

    ComponentRate(SalaryComponent component, SalaryComponent.RateSpec spec) {
        this.component = component;
        this.effectiveFrom = spec.effectiveFrom();
        this.effectiveTo = spec.effectiveTo();
        this.lowerBound = spec.lowerBound();
        this.upperBound = spec.upperBound();
        this.fixedAmount = spec.fixedAmount() == null ? BigDecimal.ZERO : spec.fixedAmount();
        this.ratePercent = spec.ratePercent() == null ? BigDecimal.ZERO : spec.ratePercent();
    }

    public boolean validOn(LocalDate date) {
        return !date.isBefore(effectiveFrom) && (effectiveTo == null || !date.isAfter(effectiveTo));
    }
}
