package com.schoolmanagement.finance.domain.model;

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
import java.util.UUID;

/** One fee of a structure. term_id NULL = an annual charge. Checked through its structure (tenant). */
@Entity
@Table(schema = "finance", name = "fee_structure_items")
@AttributeOverride(name = "id", column = @Column(name = "item_id"))
@Getter
public class FeeStructureItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fee_structure_id", nullable = false, updatable = false)
    private FeeStructure structure;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private FeeCategory category;

    @Column(name = "term_id")
    private UUID termId;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "due_date")
    private LocalDate dueDate;

    protected FeeStructureItem() {
    }

    FeeStructureItem(FeeStructure structure, FeeCategory category, UUID termId, BigDecimal amount, LocalDate dueDate) {
        this.structure = structure;
        this.category = category;
        this.termId = termId;
        this.amount = amount;
        this.dueDate = dueDate;
    }
}
