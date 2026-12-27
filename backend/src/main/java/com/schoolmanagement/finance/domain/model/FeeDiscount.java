package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * A discount for one student (sibling, staff child ...). Category empty = the whole invoice; year empty = every year.
 * Applied when invoices are generated; FIXED discounts apply to each invoice.
 */
@Entity
@Table(schema = "finance", name = "fee_discounts")
@AttributeOverride(name = "id", column = @Column(name = "discount_id"))
@AuditedEntity
@Getter
public class FeeDiscount extends TenantOwnedEntity {

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "category_id")
    private FeeCategory category;

    @Column(name = "academic_year_id")
    private UUID academicYearId;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false)
    private DiscountType type;

    @Column(name = "discount_value", nullable = false)
    private BigDecimal value;

    @Column(name = "reason")
    private String reason;

    @Column(name = "approved_by")
    private UUID approvedBy;

    protected FeeDiscount() {
    }

    public FeeDiscount(UUID studentId, FeeCategory category, UUID academicYearId, DiscountType type, BigDecimal value,
                       String reason, UUID approvedBy) {
        this.studentId = Objects.requireNonNull(studentId);
        this.category = category;
        this.academicYearId = academicYearId;
        if (type == null) {
            throw new BusinessRuleViolationException("TYPE_REQUIRED", "Choose a percentage or a fixed amount.");
        }
        if (value == null || value.signum() <= 0) {
            throw new BusinessRuleViolationException("INVALID_VALUE", "The discount must be more than zero.");
        }
        if (type == DiscountType.PERCENTAGE && value.compareTo(Money.HUNDRED) > 0) {
            throw new BusinessRuleViolationException("INVALID_VALUE", "A percentage discount cannot exceed 100%.");
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleViolationException("REASON_REQUIRED", "Give the reason for the discount.");
        }
        this.type = type;
        this.value = Money.normalize(value);
        this.reason = reason.trim();
        this.approvedBy = approvedBy;
    }

    public boolean appliesToYear(UUID yearId) {
        return academicYearId == null || academicYearId.equals(yearId);
    }
}
