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

/** One debit or credit line of a journal (never both). */
@Entity
@Table(schema = "accounting", name = "journal_entry_lines")
@AttributeOverride(name = "id", column = @Column(name = "line_id"))
@Getter
public class JournalLine extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_id", nullable = false, updatable = false)
    private JournalEntry journal;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "debit_amount", nullable = false, updatable = false)
    private BigDecimal debit;

    @Column(name = "credit_amount", nullable = false, updatable = false)
    private BigDecimal credit;

    @Column(name = "description", updatable = false)
    private String description;

    @Column(name = "line_order", nullable = false, updatable = false)
    private short lineOrder;

    protected JournalLine() {
    }

    JournalLine(JournalEntry journal, UUID accountId, BigDecimal debit, BigDecimal credit, String description, short lineOrder) {
        this.journal = journal;
        this.accountId = accountId;
        this.debit = debit;
        this.credit = credit;
        this.description = description;
        this.lineOrder = lineOrder;
    }
}
