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
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;

/** A scholarship programme (sponsor, type and value); students are awarded it by {@link StudentScholarship}. */
@Entity
@Table(schema = "finance", name = "scholarships")
@AttributeOverride(name = "id", column = @Column(name = "scholarship_id"))
@AuditedEntity
@Getter
public class Scholarship extends TenantOwnedEntity {

    @Column(name = "scholarship_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "scholarship_type", nullable = false)
    private ScholarshipType type;

    @Column(name = "value")
    private BigDecimal value;

    @Column(name = "sponsor_name")
    private String sponsorName;

    protected Scholarship() {
    }

    public Scholarship(String name, ScholarshipType type, BigDecimal value, String sponsorName) {
        update(name, type, value, sponsorName);
    }

    public void update(String newName, ScholarshipType newType, BigDecimal newValue, String sponsor) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 150) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "The scholarship name is required (max 150 characters).");
        }
        if (newType == null) {
            throw new BusinessRuleViolationException("TYPE_REQUIRED", "Choose full, percentage or fixed.");
        }
        if (newType != ScholarshipType.FULL && (newValue == null || newValue.signum() <= 0)) {
            throw new BusinessRuleViolationException("INVALID_VALUE", "Give the percentage or amount of the scholarship.");
        }
        if (newType == ScholarshipType.PERCENTAGE && newValue.compareTo(Money.HUNDRED) > 0) {
            throw new BusinessRuleViolationException("INVALID_VALUE", "A percentage cannot exceed 100%.");
        }
        this.name = newName.trim();
        this.type = newType;
        this.value = newType == ScholarshipType.FULL ? null : Money.normalize(newValue);
        this.sponsorName = sponsor == null || sponsor.isBlank() ? null : sponsor.trim();
    }
}
