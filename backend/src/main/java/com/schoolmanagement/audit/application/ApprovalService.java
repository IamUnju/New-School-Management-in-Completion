package com.schoolmanagement.audit.application;

import com.schoolmanagement.audit.ApprovalApi;
import com.schoolmanagement.audit.ApproverDirectory;
import com.schoolmanagement.audit.domain.model.ApprovalRequest;
import com.schoolmanagement.audit.domain.model.ApprovalStep;
import com.schoolmanagement.audit.domain.model.ApprovalWorkflow;
import com.schoolmanagement.audit.domain.repository.ApprovalRequestRepository;
import com.schoolmanagement.audit.domain.repository.ApprovalWorkflowRepository;
import com.schoolmanagement.audit.events.ApprovalDecidedEvent;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The approval engine. Each step is decided by a user holding the step's role (Super Administrator may act on any
 * step); unless the workflow allows self-approval, the requester never decides their own request. Requests are locked
 * while being decided. Default workflows are created for a school the first time they are needed.
 */
@Service
public class ApprovalService implements ApprovalApi {

    /** name, module, description, default role of the single step, self-approval allowed. */
    record Default(String name, String module, String description, String roleName, boolean selfApproval) {
    }

    static final List<Default> DEFAULTS = List.of(
            new Default(RESULT_PUBLICATION, "examinations", "Publication of examination results", "Head Teacher", true),
            new Default(PAYMENT_REVERSAL, "finance", "Reversal of a confirmed fee payment", "School Administrator", false),
            new Default(PAYROLL_APPROVAL, "payroll", "Approval of a calculated payroll", "School Administrator", false),
            new Default(EXPENSE_APPROVAL, "accounting", "Approval of an expense request", "School Administrator", false));

    private final ApprovalWorkflowRepository workflows;
    private final ApprovalRequestRepository requests;
    private final ApproverDirectory directory;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ApprovalService(ApprovalWorkflowRepository workflows, ApprovalRequestRepository requests, ApproverDirectory directory,
                           ApplicationEventPublisher events, Clock clock) {
        this.workflows = workflows;
        this.requests = requests;
        this.directory = directory;
        this.events = events;
        this.clock = clock;
    }

    /** Creates the default workflows that are missing for the current school (idempotent). */
    @Transactional
    public void ensureDefaults() {
        UUID schoolId = TenantContext.requireSchoolId();
        for (Default d : DEFAULTS) {
            if (workflows.findByName(d.name()).isEmpty()) {
                ApprovalWorkflow workflow = new ApprovalWorkflow(d.name(), d.module(), d.description(), d.selfApproval());
                directory.roleIdByName(schoolId, d.roleName()).ifPresent(role -> workflow.replaceSteps(List.of(role)));
                workflows.save(workflow);
            }
        }
        workflows.flush();
    }

    ApprovalWorkflow workflow(String name) {
        return workflows.findByName(name).orElseGet(() -> {
            ensureDefaults();
            return workflows.findByName(name).orElseThrow(() -> new BusinessRuleViolationException("NO_WORKFLOW", "Approval workflow " + name + " does not exist."));
        });
    }

    @Override
    @Transactional
    public Status submit(String workflowName, String entityType, UUID entityId, String summary, BigDecimal amount, UUID requestedBy) {
        ApprovalWorkflow workflow = workflow(workflowName);
        Optional<ApprovalRequest> open = requests.findOfEntity(workflowName, entityType, entityId).stream()
                .filter(ApprovalRequest::pending).findFirst();
        if (open.isPresent()) {
            open.get().updateSummary(summary, amount);
            return toStatus(open.get());
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        ApprovalRequest request = requests.save(new ApprovalRequest(workflow, entityType, entityId, summary, amount, requestedBy, now));
        requests.flush();
        if (workflow.stepCount() == 0) {
            request.approveWithoutSteps(now);
            publish(request, "APPROVED", requestedBy, null);
            return toStatus(request);
        }
        // self-approval: the requester's own steps pass at once
        Optional<AuthenticatedUser> user = CurrentUser.find();
        while (workflow.isAllowSelfApproval() && request.pending() && user.isPresent()
                && user.get().userId().equals(requestedBy) && canAct(user.get(), workflow, request.getCurrentStep())) {
            boolean last = request.approveStep(requestedBy, "Approved by the requester", workflow.stepCount(), now);
            if (last) {
                publish(request, "APPROVED", requestedBy, null);
            }
        }
        return toStatus(request);
    }

    @Override
    @Transactional
    public Status decide(String workflowName, String entityType, UUID entityId, boolean approve, String comment) {
        ApprovalRequest open = requests.findOfEntity(workflowName, entityType, entityId).stream()
                .filter(ApprovalRequest::pending).findFirst()
                .orElseThrow(() -> new BusinessRuleViolationException("NO_PENDING_APPROVAL", "Nothing is waiting for approval here."));
        return decide(open.getId(), approve, comment);
    }

    /** Decides a request by id (approvals inbox). */
    @Transactional
    public Status decide(UUID requestId, boolean approve, String comment) {
        ApprovalRequest request = requests.lock(requestId).orElseThrow(() -> new ResourceNotFoundException("Approval request", requestId));
        if (!request.pending()) {
            throw new BusinessRuleViolationException("APPROVAL_DECIDED", "This request has already been decided.");
        }
        ApprovalWorkflow workflow = request.getWorkflow();
        AuthenticatedUser user = CurrentUser.require();
        if (!workflow.isAllowSelfApproval() && user.userId().equals(request.getRequestedBy())) {
            throw new BusinessRuleViolationException("SAME_PERSON", "Someone other than the requester must decide this request.");
        }
        if (!canAct(user, workflow, request.getCurrentStep())) {
            throw new AccessDeniedException("This step must be decided by: " + waitingFor(workflow, request.getCurrentStep()) + ".");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (approve) {
            if (request.approveStep(user.userId(), comment, workflow.stepCount(), now)) {
                publish(request, "APPROVED", user.userId(), comment);
            }
        } else {
            request.reject(user.userId(), comment, now);
            publish(request, "REJECTED", user.userId(), comment);
        }
        return toStatus(request);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Status> status(String workflowName, String entityType, UUID entityId) {
        return requests.findOfEntity(workflowName, entityType, entityId).stream().findFirst().map(this::toStatus);
    }

    @Override
    @Transactional
    public void cancel(String workflowName, String entityType, UUID entityId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        requests.findOfEntity(workflowName, entityType, entityId).stream().filter(ApprovalRequest::pending)
                .forEach(r -> r.cancel(now));
    }

    /** True when the user may decide the step (Super Administrator always may). */
    boolean canAct(AuthenticatedUser user, ApprovalWorkflow workflow, int stepNumber) {
        if (user.superAdministrator()) {
            return true;
        }
        Optional<ApprovalStep> step = workflow.step(stepNumber);
        return step.isPresent() && directory.roleIdsOf(user.userId()).contains(step.get().getRoleId());
    }

    String waitingFor(ApprovalWorkflow workflow, int stepNumber) {
        return workflow.step(stepNumber).map(s -> directory.roleNames(List.of(s.getRoleId())).getOrDefault(s.getRoleId(), "?"))
                .orElse("?");
    }

    private void publish(ApprovalRequest request, String outcome, UUID by, String comment) {
        events.publishEvent(new ApprovalDecidedEvent(request.getSchoolId() != null ? request.getSchoolId() : TenantContext.requireSchoolId(),
                request.getId(), request.getWorkflow().getName(), request.getEntityType(), request.getEntityId(), outcome, by,
                comment, clock.instant()));
    }

    Status toStatus(ApprovalRequest r) {
        int steps = r.getWorkflow().stepCount();
        return new Status(r.getId(), r.getStatus(), r.getCurrentStep(), steps,
                r.pending() ? waitingFor(r.getWorkflow(), r.getCurrentStep()) : null);
    }

    /** Requests the user may decide now. */
    @Transactional(readOnly = true)
    public List<ApprovalRequest> decidableBy(AuthenticatedUser user) {
        List<ApprovalRequest> result = new ArrayList<>();
        for (ApprovalRequest r : requests.findPending()) {
            if ((r.getWorkflow().isAllowSelfApproval() || !user.userId().equals(r.getRequestedBy()))
                    && canAct(user, r.getWorkflow(), r.getCurrentStep())) {
                result.add(r);
            }
        }
        return result;
    }
}
