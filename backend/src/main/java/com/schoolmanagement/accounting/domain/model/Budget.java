package com.schoolmanagement.accounting.domain.model;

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
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A budget for an academic year: an allocation per income or expense account. DRAFT → APPROVED → CLOSED. */
@Entity
@Table(schema = "accounting", name = "budgets")
@AttributeOverride(name = "id", column = @Column(name = "budget_id"))
@AuditedEntity
@Getter
public class Budget extends TenantOwnedEntity {

    @Column(name = "academic_year_id", nullable = false, updatable = false)
    private UUID academicYearId;

    @Column(name = "budget_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private BudgetStatus status;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @OneToMany(mappedBy = "budget", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BudgetItem> items = new ArrayList<>();

    protected Budget() {
    }

    public Budget(UUID academicYearId, String name, OffsetDateTime now) {
        this.academicYearId = academicYearId;
        this.name = name.trim();
        this.status = BudgetStatus.DRAFT;
        this.createdAt = now;
    }

    public void rename(String newName) {
        requireDraft();
        this.name = newName.trim();
    }

    /** Replaces the allocations (account → amount, note). Only while DRAFT. */
    public void replaceItems(Map<UUID, BigDecimal> amounts, Map<UUID, String> notes) {
        requireDraft();
        Set<UUID> keep = new HashSet<>(amounts.keySet());
        items.removeIf(i -> !keep.contains(i.getAccountId()));
        for (Map.Entry<UUID, BigDecimal> e : amounts.entrySet()) {
            if (e.getValue() == null || e.getValue().signum() < 0) {
                throw new BusinessRuleViolationException("BUDGET_AMOUNT", "Budget amounts cannot be negative.");
            }
            items.stream().filter(i -> i.getAccountId().equals(e.getKey())).findFirst()
                    .ifPresentOrElse(i -> i.update(e.getValue(), notes.get(e.getKey())),
                            () -> items.add(new BudgetItem(this, e.getKey(), e.getValue(), notes.get(e.getKey()))));
        }
    }

    public void approve(UUID by, OffsetDateTime at) {
        requireDraft();
        if (items.isEmpty()) {
            throw new BusinessRuleViolationException("BUDGET_EMPTY", "Add at least one budget line first.");
        }
        status = BudgetStatus.APPROVED;
        approvedBy = by;
        approvedAt = at;
    }

    public void close() {
        if (status != BudgetStatus.APPROVED) {
            throw new BusinessRuleViolationException("BUDGET_NOT_APPROVED", "Only an approved budget can be closed.");
        }
        status = BudgetStatus.CLOSED;
    }

    private void requireDraft() {
        if (status != BudgetStatus.DRAFT) {
            throw new BusinessRuleViolationException("BUDGET_LOCKED", "Only a draft budget can be changed.");
        }
    }

    public List<BudgetItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public BigDecimal total() {
        return items.stream().map(BudgetItem::getAllocated).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
