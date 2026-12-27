package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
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

import java.time.OffsetDateTime;
import java.util.UUID;

/** A request to reverse a payment. A different person with FINANCE_PAYMENT_REVERSE approves or rejects it. */
@Entity
@Table(schema = "finance", name = "payment_reversal_requests")
@AttributeOverride(name = "id", column = @Column(name = "request_id"))
@AuditedEntity
@Getter
public class PaymentReversalRequest extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, updatable = false)
    private Payment payment;

    @Column(name = "reason", nullable = false, updatable = false)
    private String reason;

    @Column(name = "requested_by", nullable = false, updatable = false)
    private UUID requestedBy;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private OffsetDateTime requestedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ReversalRequestStatus status;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;

    @Column(name = "decision_note")
    private String decisionNote;

    protected PaymentReversalRequest() {
    }

    public PaymentReversalRequest(Payment payment, String reason, UUID requestedBy, OffsetDateTime at) {
        if (!payment.isConfirmed()) {
            throw new BusinessRuleViolationException("PAYMENT_NOT_CONFIRMED", "Only a confirmed payment can be reversed.");
        }
        if (reason == null || reason.trim().length() < 5) {
            throw new BusinessRuleViolationException("REASON_REQUIRED", "Explain why the payment must be reversed (at least 5 characters).");
        }
        this.payment = payment;
        this.reason = reason.trim();
        this.requestedBy = requestedBy;
        this.requestedAt = at;
        this.status = ReversalRequestStatus.PENDING;
    }

    public void approve(UUID approver, String note, OffsetDateTime at) {
        decide(approver, note, at, ReversalRequestStatus.APPROVED);
    }

    public void reject(UUID approver, String note, OffsetDateTime at) {
        if (note == null || note.isBlank()) {
            throw new BusinessRuleViolationException("NOTE_REQUIRED", "Say why the reversal is rejected.");
        }
        decide(approver, note, at, ReversalRequestStatus.REJECTED);
    }

    private void decide(UUID approver, String note, OffsetDateTime at, ReversalRequestStatus outcome) {
        if (status != ReversalRequestStatus.PENDING) {
            throw new BusinessRuleViolationException("ALREADY_DECIDED", "This reversal request was already " + status.name().toLowerCase() + ".");
        }
        if (approver.equals(requestedBy)) {
            throw new BusinessRuleViolationException("SAME_PERSON", "Another person must approve or reject your own reversal request.");
        }
        this.status = outcome;
        this.decidedBy = approver;
        this.decidedAt = at;
        this.decisionNote = note == null || note.isBlank() ? null : note.trim();
    }
}
