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

import java.util.UUID;

/** One step of a workflow: decided by a user holding the role. */
@Entity
@Table(schema = "audit", name = "approval_steps")
@AttributeOverride(name = "id", column = @Column(name = "step_id"))
@Getter
public class ApprovalStep extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workflow_id", nullable = false, updatable = false)
    private ApprovalWorkflow workflow;

    @Column(name = "step_number", nullable = false)
    private short stepNumber;

    @Column(name = "role_id", nullable = false)
    private UUID roleId;

    protected ApprovalStep() {
    }

    ApprovalStep(ApprovalWorkflow workflow, int stepNumber, UUID roleId) {
        this.workflow = workflow;
        this.stepNumber = (short) stepNumber;
        this.roleId = roleId;
    }
}
