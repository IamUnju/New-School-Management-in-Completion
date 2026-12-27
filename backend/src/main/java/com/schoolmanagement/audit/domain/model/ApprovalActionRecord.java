package com.schoolmanagement.audit.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Who approved or rejected which step, when and why. */
@Entity
@Table(schema = "audit", name = "approval_actions")
@AttributeOverride(name = "id", column = @Column(name = "action_id"))
@Getter
public class ApprovalActionRecord extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false, updatable = false)
    private ApprovalRequest request;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "action", nullable = false, updatable = false)
    private String action;

    @Column(name = "comments", updatable = false)
    private String comments;

    @Column(name = "action_date", nullable = false, updatable = false)
    private OffsetDateTime actionDate;

    protected ApprovalActionRecord() {
    }

    ApprovalActionRecord(ApprovalRequest request, UUID userId, String action, String comments, OffsetDateTime actionDate) {
        this.request = request;
        this.userId = userId;
        this.action = action;
        this.comments = comments == null || comments.isBlank() ? null : comments.trim();
        this.actionDate = actionDate;
    }
}
