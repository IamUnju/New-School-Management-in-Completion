package com.schoolmanagement.accounting.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** An approved expense (the bill). It is posted to the ledger as it is paid (one journal per expense payment). */
@Entity
@Table(schema = "accounting", name = "expense_records")
@AttributeOverride(name = "id", column = @Column(name = "expense_id"))
@AuditedEntity
@Getter
public class ExpenseRecord extends TenantOwnedEntity {

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "request_id", updatable = false)
    private UUID requestId;

    @Column(name = "amount", nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "expense_date", nullable = false)
    private LocalDate date;

    @Column(name = "description")
    private String description;

    @Column(name = "receipt_url")
    private String receiptUrl;

    @Column(name = "journal_id")
    private UUID journalId;

    @Column(name = "supplier")
    private String supplier;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected ExpenseRecord() {
    }

    public ExpenseRecord(ExpenseRequest request, UUID categoryId, BigDecimal amount, LocalDate date, String description,
                         String supplier, UUID createdBy, OffsetDateTime now) {
        if (request.getStatus() != ExpenseRequestStatus.APPROVED) {
            throw new BusinessRuleViolationException("EXPENSE_NOT_APPROVED", "Only an approved expense request can be recorded.");
        }
        if (amount.compareTo(request.getAmount()) > 0) {
            throw new BusinessRuleViolationException("EXPENSE_ABOVE_APPROVED",
                    "The expense is more than the approved amount (" + request.getAmount().toPlainString() + ").");
        }
        this.requestId = request.getId();
        this.categoryId = categoryId;
        this.amount = amount;
        this.date = date;
        this.description = description;
        this.supplier = supplier;
        this.createdBy = createdBy;
        this.createdAt = now;
    }

    public void attachReceipt(String key) {
        this.receiptUrl = key;
    }
}
