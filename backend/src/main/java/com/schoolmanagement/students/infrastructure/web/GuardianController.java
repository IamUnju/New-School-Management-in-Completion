package com.schoolmanagement.students.infrastructure.web;

import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageResponse;
import com.schoolmanagement.students.application.dto.request.GuardianRequest;
import com.schoolmanagement.students.application.dto.request.PortalAccountRequest;
import com.schoolmanagement.students.application.dto.response.GuardianResponse;
import com.schoolmanagement.students.application.dto.response.StudentListItem;
import com.schoolmanagement.students.application.usecase.ManageGuardiansUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/students/guardians")
@Tag(name = "Guardians")
class GuardianController {

    private final ManageGuardiansUseCase guardians;

    GuardianController(ManageGuardiansUseCase guardians) {
        this.guardians = guardians;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    @Operation(summary = "Search guardians by name or phone")
    PageResponse<GuardianResponse> search(@RequestParam(required = false) String q, Pageable pageable) {
        return guardians.search(q, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    ApiResponse<GuardianResponse> get(@PathVariable UUID id) {
        return ApiResponse.of(guardians.get(id));
    }

    @GetMapping("/{id}/students")
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    ApiResponse<List<StudentListItem>> children(@PathVariable UUID id) {
        return ApiResponse.of(guardians.children(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    ApiResponse<GuardianResponse> update(@PathVariable UUID id, @Valid @RequestBody GuardianRequest request) {
        return ApiResponse.of(guardians.update(id, request));
    }

    @PostMapping("/{id}/portal-account")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('STUDENT_MANAGE') and hasAuthority('IDENTITY_USER_MANAGE')")
    @Operation(summary = "Create the parent portal account (sign-in by phone + SMS code)")
    ApiResponse<GuardianResponse> portalAccount(@PathVariable UUID id,
                                                @Valid @RequestBody(required = false) PortalAccountRequest request) {
        return ApiResponse.of(guardians.createPortalAccount(id, request));
    }
}
