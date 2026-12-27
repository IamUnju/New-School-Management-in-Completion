package com.schoolmanagement.audit.infrastructure.web;

import com.schoolmanagement.audit.application.ApprovalQueries;
import com.schoolmanagement.audit.application.dto.request.ApprovalRequests;
import com.schoolmanagement.audit.application.dto.response.ApprovalResponses;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Approvals inbox (any signed-in user sees what their roles may decide) and workflow configuration. */
@RestController
@RequestMapping("/api/v1/approvals")
@Tag(name = "Approvals")
class ApprovalController {

    private final ApprovalQueries approvals;

    ApprovalController(ApprovalQueries approvals) {
        this.approvals = approvals;
    }

    @GetMapping("/inbox")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Requests waiting for a role the signed-in user holds")
    ApiResponse<List<ApprovalResponses.Request>> inbox() {
        return ApiResponse.of(approvals.inbox());
    }

    @GetMapping
    @PreAuthorize("hasAuthority('APPROVAL_WORKFLOW_MANAGE') or hasAuthority('AUDIT_VIEW')")
    PageResponse<ApprovalResponses.Request> history(@RequestParam(required = false) String status,
                                                    @RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return approvals.history(status, page, size);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Approve the current step (the user must hold the step's role)")
    ApiResponse<ApprovalResponses.Request> approve(@PathVariable UUID id, @Valid @RequestBody(required = false) ApprovalRequests.Decision request) {
        return ApiResponse.of(approvals.decide(id, true, request == null ? null : request.comment()));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("isAuthenticated()")
    ApiResponse<ApprovalResponses.Request> reject(@PathVariable UUID id, @Valid @RequestBody ApprovalRequests.Decision request) {
        return ApiResponse.of(approvals.decide(id, false, request.comment()));
    }

    @GetMapping("/workflows")
    @PreAuthorize("hasAuthority('APPROVAL_WORKFLOW_MANAGE') or hasAuthority('AUDIT_VIEW')")
    ApiResponse<List<ApprovalResponses.Workflow>> workflows() {
        return ApiResponse.of(approvals.workflows());
    }

    @PutMapping("/workflows/{id}")
    @PreAuthorize("hasAuthority('APPROVAL_WORKFLOW_MANAGE')")
    @Operation(summary = "Set the steps (roles in order), self-approval and whether the workflow applies")
    ApiResponse<ApprovalResponses.Workflow> update(@PathVariable UUID id, @Valid @RequestBody ApprovalRequests.WorkflowUpdate request) {
        return ApiResponse.of(approvals.update(id, request));
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('APPROVAL_WORKFLOW_MANAGE')")
    ApiResponse<List<ApprovalResponses.Role>> roles() {
        return ApiResponse.of(approvals.roles());
    }
}
