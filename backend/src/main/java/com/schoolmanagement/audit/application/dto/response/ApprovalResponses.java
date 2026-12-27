package com.schoolmanagement.audit.application.dto.response;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Responses of the approvals screens. */
public final class ApprovalResponses {

    private ApprovalResponses() {
    }

    public record Action(String userName, String action, String comment, OffsetDateTime at) {
    }

    public record Request(UUID id, String workflowName, String workflowDescription, String entityType, UUID entityId,
                          String summary, BigDecimal amount, String status, int currentStep, int steps, String waitingFor,
                          String requestedBy, OffsetDateTime createdAt, String decidedBy, OffsetDateTime decidedAt,
                          boolean canDecide, List<Action> actions) {
    }

    public record Step(int stepNumber, UUID roleId, String roleName) {
    }

    public record Workflow(UUID id, String name, String moduleName, String description, boolean allowSelfApproval,
                           boolean active, List<Step> steps) {
    }

    public record Role(UUID id, String name) {
    }
}
