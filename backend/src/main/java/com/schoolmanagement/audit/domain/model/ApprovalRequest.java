package com.schoolmanagement.audit.domain.model;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One record waiting for approval, moving through the workflow's steps. */
@Entity
@Table(schema = "audit", name = "approval_requests")
@AttributeOverride(name = "id", column = @Column(name = "request_id"))
@Getter
public class ApprovalRequest extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workflow_id", nullable = false, updatable = false)
    private ApprovalWorkflow workflow;

    @Column(name = "entity_type", nullable = false, updatable = false)
    private String entityType;

    @Column(name = "entity_id", nullable = false, updatable = false)
    private UUID entityId;

    @Column(name = "current_step", nullable = false)
    private short currentStep;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "requested_by")
    private UUID requestedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "summary")
    private String summary;

    @Column(name = "amount")
    private BigDecimal amount;

    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("actionDate")
    private List<ApprovalActionRecord> actions = new ArrayList<>();

    protected ApprovalRequest() {
    }

    public ApprovalRequest(ApprovalWorkflow workflow, String entityType, UUID entityId, String summary, BigDecimal amount,
                           UUID requestedBy, OffsetDateTime now) {
        this.workflow = workflow;
        this.entityType = entityType;
        this.entityId = entityId;
        this.summary = summary == null ? null : summary.length() > 500 ? summary.substring(0, 500) : summary;
        this.amount = amount;
        this.requestedBy = requestedBy;
        this.createdAt = now;
        this.currentStep = 1;
        this.status = "PENDING";
    }

    public boolean pending() {
        return "PENDING".equals(status);
    }

    /** Records an approval of the current step; returns true when this was the last step. */
    public boolean approveStep(UUID by, String comment, int totalSteps, OffsetDateTime now) {
        requirePending();
        actions.add(new ApprovalActionRecord(this, by, "APPROVE", comment, now));
        if (currentStep >= totalSteps) {
            finish("APPROVED", by, now);
            return true;
        }
        currentStep++;
        return false;
    }

    public void reject(UUID by, String comment, OffsetDateTime now) {
        requirePending();
        if (comment == null || comment.isBlank()) {
            throw new BusinessRuleViolationException("REASON_REQUIRED", "Give the reason for rejecting.");
        }
        actions.add(new ApprovalActionRecord(this, by, "REJECT", comment, now));
        finish("REJECTED", by, now);
    }

    /** Passes at once (no steps configured). */
    public void approveWithoutSteps(OffsetDateTime now) {
        finish("APPROVED", requestedBy, now);
    }

    public void cancel(OffsetDateTime now) {
        if (pending()) {
            this.status = "CANCELLED";
            this.decidedAt = now;
        }
    }

    public void updateSummary(String newSummary, BigDecimal newAmount) {
        this.summary = newSummary == null ? null : newSummary.length() > 500 ? newSummary.substring(0, 500) : newSummary;
        this.amount = newAmount;
    }

    private void finish(String outcome, UUID by, OffsetDateTime now) {
        this.status = outcome;
        this.decidedBy = by;
        this.decidedAt = now;
    }

    private void requirePending() {
        if (!pending()) {
            throw new BusinessRuleViolationException("APPROVAL_DECIDED", "This request has already been decided.");
        }
    }
}
