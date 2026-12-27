package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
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

/**
 * The fee condition for an examination number: at least {@code minimumPercentPaid} of the term's fees paid
 * (counting arrears as owed when {@code includeArrears}). Grade level empty = the general rule.
 */
@Entity
@Table(schema = "examinations", name = "examination_clearance_rules")
@AttributeOverride(name = "id", column = @Column(name = "rule_id"))
@Getter
public class ExaminationClearanceRule extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "examination_id", nullable = false, updatable = false)
    private Examination examination;

    @Column(name = "grade_level_id", updatable = false)
    private UUID gradeLevelId;

    @Column(name = "minimum_percent_paid", nullable = false)
    private BigDecimal minimumPercentPaid;

    @Column(name = "include_arrears", nullable = false)
    private boolean includeArrears;

    protected ExaminationClearanceRule() {
    }

    ExaminationClearanceRule(Examination examination, UUID gradeLevelId, BigDecimal minimumPercentPaid, boolean includeArrears) {
        this.examination = examination;
        this.gradeLevelId = gradeLevelId;
        change(minimumPercentPaid, includeArrears);
    }

    void change(BigDecimal minimum, boolean arrears) {
        if (minimum == null || minimum.signum() < 0 || minimum.compareTo(Money.HUNDRED) > 0) {
            throw new BusinessRuleViolationException("INVALID_PERCENT", "The minimum paid must be between 0 and 100%.");
        }
        this.minimumPercentPaid = Money.normalize(minimum);
        this.includeArrears = arrears;
    }

    public boolean isGeneral() {
        return gradeLevelId == null;
    }

    /** True when the percentage paid meets the rule. */
    public boolean isSatisfiedBy(BigDecimal percentPaid, BigDecimal percentPaidWithArrears) {
        BigDecimal paid = includeArrears ? percentPaidWithArrears : percentPaid;
        return paid != null && paid.compareTo(minimumPercentPaid) >= 0;
    }
}
