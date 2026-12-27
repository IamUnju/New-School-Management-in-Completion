package com.schoolmanagement.audit.domain.model;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The ordered steps (one role each) a kind of request goes through. */
@Entity
@Table(schema = "audit", name = "approval_workflows")
@AttributeOverride(name = "id", column = @Column(name = "workflow_id"))
@Getter
public class ApprovalWorkflow extends TenantOwnedEntity {

    @Column(name = "workflow_name", nullable = false, updatable = false)
    private String name;

    @Column(name = "module_name", nullable = false, updatable = false)
    private String moduleName;

    @Column(name = "description")
    private String description;

    @Column(name = "allow_self_approval", nullable = false)
    private boolean allowSelfApproval;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @OneToMany(mappedBy = "workflow", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stepNumber")
    private List<ApprovalStep> steps = new ArrayList<>();

    protected ApprovalWorkflow() {
    }

    public ApprovalWorkflow(String name, String moduleName, String description, boolean allowSelfApproval) {
        this.name = name;
        this.moduleName = moduleName;
        this.description = description;
        this.allowSelfApproval = allowSelfApproval;
        this.active = true;
    }

    /** Replaces the steps (in order); a role may appear only once. */
    public void replaceSteps(List<UUID> roleIds) {
        if (roleIds.size() > 5) {
            throw new BusinessRuleViolationException("TOO_MANY_STEPS", "A workflow has at most 5 steps.");
        }
        if (new HashSet<>(roleIds).size() != roleIds.size()) {
            throw new BusinessRuleViolationException("DUPLICATE_STEP", "A role can approve only one step.");
        }
        steps.clear();
        for (int i = 0; i < roleIds.size(); i++) {
            steps.add(new ApprovalStep(this, i + 1, roleIds.get(i)));
        }
    }

    public void configure(boolean selfApproval, boolean isActive) {
        this.allowSelfApproval = selfApproval;
        this.active = isActive;
    }

    /** Number of steps that apply (an inactive workflow has none: requests pass at once). */
    public int stepCount() {
        return active ? steps.size() : 0;
    }

    public Optional<ApprovalStep> step(int number) {
        return steps.stream().filter(s -> s.getStepNumber() == number).findFirst();
    }
}
