package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Who approved or rejected a result, when and why (history: a recomputed result is approved again). */
@Entity
@Table(schema = "examinations", name = "result_approvals")
@AttributeOverride(name = "id", column = @Column(name = "approval_id"))
@Getter
public class ResultApproval extends BaseEntity {

    @Column(name = "result_id", nullable = false, updatable = false)
    private UUID resultId;

    @Column(name = "approved_by", nullable = false, updatable = false)
    private UUID decidedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, updatable = false)
    private ResultStatus decision;

    @Column(name = "comments", updatable = false)
    private String comments;

    @Column(name = "approved_at", nullable = false, updatable = false)
    private OffsetDateTime decidedAt;

    protected ResultApproval() {
    }

    public ResultApproval(UUID resultId, UUID decidedBy, ResultStatus decision, String comments, OffsetDateTime decidedAt) {
        this.resultId = resultId;
        this.decidedBy = decidedBy;
        this.decision = decision;
        this.comments = comments;
        this.decidedAt = decidedAt;
    }
}
