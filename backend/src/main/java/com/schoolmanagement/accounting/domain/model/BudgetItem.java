package com.schoolmanagement.accounting.domain.model;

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

@Entity
@Table(schema = "accounting", name = "budget_items")
@AttributeOverride(name = "id", column = @Column(name = "budget_item_id"))
@Getter
public class BudgetItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false, updatable = false)
    private Budget budget;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "allocated_amount", nullable = false)
    private BigDecimal allocated;

    @Column(name = "notes")
    private String notes;

    protected BudgetItem() {
    }

    BudgetItem(Budget budget, UUID accountId, BigDecimal allocated, String notes) {
        this.budget = budget;
        this.accountId = accountId;
        this.allocated = allocated;
        this.notes = notes;
    }

    void update(BigDecimal allocated, String notes) {
        this.allocated = allocated;
        this.notes = notes;
    }
}
