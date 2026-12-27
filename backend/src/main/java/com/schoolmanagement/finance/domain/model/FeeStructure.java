package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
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
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The fees of one grade level for one academic year. Items are charged per term (term set) or once a year
 * (term empty: billed on the student's first invoice of the year). Only DRAFT structures can be edited; an
 * ACTIVE structure is used by invoicing and changed by copying it into a new draft.
 */
@Entity
@Table(schema = "finance", name = "fee_structures")
@AttributeOverride(name = "id", column = @Column(name = "fee_structure_id"))
@AuditedEntity
@Getter
public class FeeStructure extends TenantOwnedEntity {

    @Column(name = "academic_year_id", nullable = false, updatable = false)
    private UUID academicYearId;

    @Column(name = "grade_level_id", nullable = false, updatable = false)
    private UUID gradeLevelId;

    @Column(name = "structure_name", nullable = false)
    private String name;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private FeeStructureStatus status;

    @OneToMany(mappedBy = "structure", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<FeeStructureItem> items = new LinkedHashSet<>();

    protected FeeStructure() {
    }

    public FeeStructure(UUID academicYearId, UUID gradeLevelId, String name, LocalDate effectiveFrom, LocalDate effectiveTo) {
        this.academicYearId = Objects.requireNonNull(academicYearId);
        this.gradeLevelId = Objects.requireNonNull(gradeLevelId);
        this.status = FeeStructureStatus.DRAFT;
        update(name, effectiveFrom, effectiveTo);
    }

    /** One line of the structure, as given by the user. */
    public record ItemSpec(FeeCategory category, UUID termId, BigDecimal amount, LocalDate dueDate) {
    }

    public void update(String newName, LocalDate from, LocalDate to) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 150) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "The fee structure name is required (max 150 characters).");
        }
        if (from == null) {
            throw new BusinessRuleViolationException("EFFECTIVE_FROM_REQUIRED", "The date the fees apply from is required.");
        }
        if (to != null && to.isBefore(from)) {
            throw new BusinessRuleViolationException("INVALID_DATES", "The end date cannot be before the start date.");
        }
        this.name = newName.trim();
        this.effectiveFrom = from;
        this.effectiveTo = to;
    }

    /** Replaces all items (DRAFT only). */
    public void replaceItems(Collection<ItemSpec> specs) {
        requireDraft();
        Set<String> seen = new HashSet<>();
        for (ItemSpec spec : specs) {
            if (spec.category() == null) {
                throw new BusinessRuleViolationException("CATEGORY_REQUIRED", "Every item needs a fee category.");
            }
            if (spec.amount() == null || spec.amount().signum() < 0) {
                throw new BusinessRuleViolationException("INVALID_AMOUNT", "Amounts cannot be negative.");
            }
            if (!seen.add(spec.category().getId() + ":" + spec.termId())) {
                throw new BusinessRuleViolationException("DUPLICATE_ITEM",
                        spec.category().getName() + " appears twice for the same term.");
            }
        }
        items.clear();
        specs.forEach(spec -> items.add(new FeeStructureItem(this, spec.category(), spec.termId(),
                Money.normalize(spec.amount()), spec.dueDate())));
    }

    public void activate() {
        if (status != FeeStructureStatus.DRAFT) {
            throw new BusinessRuleViolationException("NOT_DRAFT", "Only a draft fee structure can be activated.");
        }
        if (items.isEmpty()) {
            throw new BusinessRuleViolationException("NO_ITEMS", "Add at least one fee before activating the structure.");
        }
        status = FeeStructureStatus.ACTIVE;
    }

    public void archive() {
        status = FeeStructureStatus.ARCHIVED;
    }

    public boolean isActive() {
        return status == FeeStructureStatus.ACTIVE;
    }

    /** Items billed for the term; annual items (no term) only when {@code includeAnnual}. */
    public List<FeeStructureItem> itemsFor(UUID termId, boolean includeAnnual) {
        return items.stream()
                .filter(i -> Objects.equals(i.getTermId(), termId) || (includeAnnual && i.getTermId() == null))
                .toList();
    }

    public BigDecimal total() {
        return Money.sum(items.stream().map(FeeStructureItem::getAmount).toList());
    }

    private void requireDraft() {
        if (status != FeeStructureStatus.DRAFT) {
            throw new BusinessRuleViolationException("NOT_DRAFT",
                    "Only a draft fee structure can be changed. Copy it to a new draft instead.");
        }
    }
}
