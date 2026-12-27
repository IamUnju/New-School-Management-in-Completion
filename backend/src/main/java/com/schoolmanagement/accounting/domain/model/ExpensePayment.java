package com.schoolmanagement.accounting.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** A payment of an expense (several may settle one expense). Posted: Dr the expense account, Cr cash/bank/mobile. */
@Entity
@Table(schema = "accounting", name = "expense_payments")
@AttributeOverride(name = "id", column = @Column(name = "payment_id"))
@AuditedEntity
@Getter
public class ExpensePayment extends TenantOwnedEntity {

    @Column(name = "expense_id", nullable = false, updatable = false)
    private UUID expenseId;

    @Column(name = "amount", nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "payment_date", nullable = false, updatable = false)
    private LocalDate date;

    @Column(name = "payment_reference", updatable = false)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(name = "paid_from", nullable = false, updatable = false)
    private CashAccount paidFrom;

    @Column(name = "journal_id")
    private UUID journalId;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected ExpensePayment() {
    }

    public ExpensePayment(UUID expenseId, BigDecimal amount, LocalDate date, String reference, CashAccount paidFrom,
                          UUID createdBy, OffsetDateTime now) {
        this.expenseId = expenseId;
        this.amount = amount;
        this.date = date;
        this.reference = reference;
        this.paidFrom = paidFrom;
        this.createdBy = createdBy;
        this.createdAt = now;
    }

    public void posted(UUID journalId) {
        this.journalId = journalId;
    }
}
