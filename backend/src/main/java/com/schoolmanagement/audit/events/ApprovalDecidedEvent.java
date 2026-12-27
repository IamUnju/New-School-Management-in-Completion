package com.schoolmanagement.audit.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/**
 * An approval request was fully approved or rejected. Published synchronously inside the deciding transaction:
 * owning modules handle it with a plain {@code @EventListener} so their action commits (or fails) together with the
 * decision.
 *
 * @param outcome APPROVED or REJECTED
 */
public record ApprovalDecidedEvent(UUID schoolId, UUID requestId, String workflowName, String entityType, UUID entityId,
                                   String outcome, UUID decidedBy, String comment, Instant occurredAt) implements DomainEvent {

    public boolean approved() {
        return "APPROVED".equals(outcome);
    }

    public boolean is(String workflow) {
        return workflowName.equals(workflow);
    }
}
