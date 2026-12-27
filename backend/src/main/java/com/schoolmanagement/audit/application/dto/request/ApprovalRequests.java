package com.schoolmanagement.audit.application.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** Requests of the approvals screens. */
public final class ApprovalRequests {

    private ApprovalRequests() {
    }

    public record Decision(@Size(max = 1000) String comment) {
    }

    /** Steps in order (one role each); an empty list means requests pass without approval. */
    public record WorkflowUpdate(@NotNull @Size(max = 5) List<@NotNull UUID> roleIds, boolean allowSelfApproval, boolean active) {
    }
}
