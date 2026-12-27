package com.schoolmanagement.audit;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/**
 * Generic approval workflows (result publication, payment reversal, payroll approval, expense approval). A module
 * submits a request for one of its records; users holding the role of the current step decide it, step by step.
 * When the last step approves, or any step rejects, {@code ApprovalDecidedEvent} is published synchronously in the
 * deciding transaction, and the owning module completes (or drops) the action in its listener.
 */
public interface ApprovalApi {

    String RESULT_PUBLICATION = "RESULT_PUBLICATION";
    String PAYMENT_REVERSAL = "PAYMENT_REVERSAL";
    String PAYROLL_APPROVAL = "PAYROLL_APPROVAL";
    String EXPENSE_APPROVAL = "EXPENSE_APPROVAL";

    /**
     * Opens a request (or returns the open one). With no steps configured the request is approved at once. When the
     * workflow allows self-approval and the requester holds the step's role, their steps are approved immediately.
     */
    Status submit(String workflowName, String entityType, UUID entityId, String summary, BigDecimal amount, UUID requestedBy);

    /** The signed-in user decides the current step of the entity's open request. */
    Status decide(String workflowName, String entityType, UUID entityId, boolean approve, String comment);

    /** The latest request of the entity, if any. */
    Optional<Status> status(String workflowName, String entityType, UUID entityId);

    /** Cancels the entity's open request (the record was withdrawn); no event is published. */
    void cancel(String workflowName, String entityType, UUID entityId);

    /**
     * @param status        PENDING, APPROVED, REJECTED or CANCELLED
     * @param waitingForRole name of the role that must decide the current step (PENDING only)
     */
    record Status(UUID requestId, String status, int currentStep, int steps, String waitingForRole) {

        public boolean approved() {
            return "APPROVED".equals(status);
        }

        public boolean pending() {
            return "PENDING".equals(status);
        }
    }
}
