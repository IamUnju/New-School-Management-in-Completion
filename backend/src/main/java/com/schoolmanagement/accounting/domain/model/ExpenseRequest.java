package com.schoolmanagement.accounting.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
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

/** A request to spend money; decided through the EXPENSE_APPROVAL workflow before it can be recorded and paid. */
@Entity
@Table(schema = "accounting", name = "expense_requests")
@AttributeOverride(name = "id", column = @Column(name = "request_id"))
@AuditedEntity
@Getter
public class ExpenseRequest extends TenantOwnedEntity {

    @Column(name = "requested_by", nullable = false, updatable = false)
    private UUID requestedBy;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "purpose", nullable = false)
    private String purpose;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false)
    private ExpenseRequestStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "needed_by")
    private LocalDate neededBy;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;

    @Column(name = "decision_note")
    private String decisionNote;

    protected ExpenseRequest() {
    }

    public ExpenseRequest(UUID requestedBy, BigDecimal amount, String purpose, UUID categoryId, LocalDate neededBy, OffsetDateTime now) {
        this.requestedBy = requestedBy;
        this.amount = amount;
        this.purpose = purpose.trim();
        this.categoryId = categoryId;
        this.neededBy = neededBy;
        this.createdAt = now;
        this.status = ExpenseRequestStatus.PENDING;
    }

    public boolean pending() {
        return status == ExpenseRequestStatus.PENDING;
    }

    public void approve(UUID by, String note, OffsetDateTime at) {
        decide(ExpenseRequestStatus.APPROVED, by, note, at);
    }

    public void reject(UUID by, String note, OffsetDateTime at) {
        decide(ExpenseRequestStatus.REJECTED, by, note, at);
    }

    public void cancel(UUID by, OffsetDateTime at) {
        if (!by.equals(requestedBy)) {
            throw new BusinessRuleViolationException("NOT_REQUESTER", "Only the requester can withdraw the request.");
        }
        decide(ExpenseRequestStatus.CANCELLED, by, "Withdrawn by the requester", at);
    }

    private void decide(ExpenseRequestStatus outcome, UUID by, String note, OffsetDateTime at) {
        if (!pending()) {
            throw new BusinessRuleViolationException("EXPENSE_DECIDED", "This expense request has already been decided.");
        }
        status = outcome;
        decidedBy = by;
        decidedAt = at;
        decisionNote = note;
    }
}
