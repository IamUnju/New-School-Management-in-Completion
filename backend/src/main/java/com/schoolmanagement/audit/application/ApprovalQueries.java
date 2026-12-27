package com.schoolmanagement.audit.application;

import com.schoolmanagement.audit.ApprovalApi;
import com.schoolmanagement.audit.ApproverDirectory;
import com.schoolmanagement.audit.application.dto.request.ApprovalRequests;
import com.schoolmanagement.audit.application.dto.response.ApprovalResponses;
import com.schoolmanagement.audit.domain.model.ApprovalRequest;
import com.schoolmanagement.audit.domain.model.ApprovalWorkflow;
import com.schoolmanagement.audit.domain.repository.ApprovalRequestRepository;
import com.schoolmanagement.audit.domain.repository.ApprovalWorkflowRepository;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** The approvals inbox, request history and workflow configuration. */
@Service
public class ApprovalQueries {

    private final ApprovalService engine;
    private final ApprovalWorkflowRepository workflows;
    private final ApprovalRequestRepository requests;
    private final ApproverDirectory directory;

    public ApprovalQueries(ApprovalService engine, ApprovalWorkflowRepository workflows, ApprovalRequestRepository requests,
                           ApproverDirectory directory) {
        this.engine = engine;
        this.workflows = workflows;
        this.requests = requests;
        this.directory = directory;
    }

    /** Requests the signed-in user can decide now. */
    @Transactional
    public List<ApprovalResponses.Request> inbox() {
        engine.ensureDefaults();
        AuthenticatedUser user = CurrentUser.require();
        Map<UUID, String> names = new HashMap<>();
        return engine.decidableBy(user).stream().map(r -> toResponse(r, true, names)).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ApprovalResponses.Request> history(String status, int page, int size) {
        AuthenticatedUser user = CurrentUser.require();
        Set<UUID> decidable = engine.decidableBy(user).stream().map(ApprovalRequest::getId).collect(Collectors.toSet());
        Map<UUID, String> names = new HashMap<>();
        var result = requests.search(status == null || status.isBlank() ? null : status,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.unsorted()));
        return PageResponse.from(result, r -> toResponse(r, decidable.contains(r.getId()), names));
    }

    @Transactional
    public ApprovalResponses.Request decide(UUID requestId, boolean approve, String comment) {
        engine.decide(requestId, approve, comment);
        ApprovalRequest request = requests.findDetailed(requestId).orElseThrow();
        return toResponse(request, false, new HashMap<>());
    }

    @Transactional
    public List<ApprovalResponses.Workflow> workflows() {
        engine.ensureDefaults();
        return workflows.findAllWithSteps().stream().map(this::toResponse).toList();
    }

    @Transactional
    public ApprovalResponses.Workflow update(UUID id, ApprovalRequests.WorkflowUpdate request) {
        ApprovalWorkflow workflow = workflows.findById(id).orElseThrow(() -> new ResourceNotFoundException("Workflow", id));
        Set<UUID> schoolRoles = new HashSet<>(directory.schoolRoles(TenantContext.requireSchoolId()).stream()
                .map(ApproverDirectory.RoleRef::id).toList());
        for (UUID role : request.roleIds()) {
            if (!schoolRoles.contains(role)) {
                throw new ResourceNotFoundException("Role", role);
            }
        }
        workflow.replaceSteps(List.of());
        workflows.flush();
        workflow.replaceSteps(request.roleIds());
        workflow.configure(request.allowSelfApproval(), request.active());
        workflows.saveAndFlush(workflow);
        return toResponse(workflow);
    }

    @Transactional(readOnly = true)
    public List<ApprovalResponses.Role> roles() {
        return directory.schoolRoles(TenantContext.requireSchoolId()).stream()
                .map(r -> new ApprovalResponses.Role(r.id(), r.name())).toList();
    }

    private ApprovalResponses.Workflow toResponse(ApprovalWorkflow w) {
        Map<UUID, String> roleNames = directory.roleNames(w.getSteps().stream().map(s -> s.getRoleId()).toList());
        return new ApprovalResponses.Workflow(w.getId(), w.getName(), w.getModuleName(), w.getDescription(), w.isAllowSelfApproval(),
                w.isActive(), w.getSteps().stream().map(s -> new ApprovalResponses.Step(s.getStepNumber(), s.getRoleId(),
                        roleNames.get(s.getRoleId()))).toList());
    }

    private ApprovalResponses.Request toResponse(ApprovalRequest r, boolean canDecide, Map<UUID, String> names) {
        ApprovalApi.Status status = engine.toStatus(r);
        return new ApprovalResponses.Request(r.getId(), r.getWorkflow().getName(), r.getWorkflow().getDescription(), r.getEntityType(),
                r.getEntityId(), r.getSummary(), r.getAmount(), r.getStatus(), r.getCurrentStep(), status.steps(),
                status.waitingForRole(), name(r.getRequestedBy(), names), r.getCreatedAt(), name(r.getDecidedBy(), names),
                r.getDecidedAt(), canDecide,
                r.getActions().stream().map(a -> new ApprovalResponses.Action(name(a.getUserId(), names), a.getAction(),
                        a.getComments(), a.getActionDate())).toList());
    }

    private String name(UUID userId, Map<UUID, String> cache) {
        return userId == null ? null : cache.computeIfAbsent(userId, id -> directory.userName(id).orElse(""));
    }
}
