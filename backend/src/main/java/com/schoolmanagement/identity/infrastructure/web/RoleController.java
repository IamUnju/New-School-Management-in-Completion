package com.schoolmanagement.identity.infrastructure.web;

import com.schoolmanagement.identity.application.dto.request.RoleRequest;
import com.schoolmanagement.identity.application.dto.response.PermissionResponse;
import com.schoolmanagement.identity.application.dto.response.RoleResponse;
import com.schoolmanagement.identity.application.usecase.ManageRolesUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/identity")
@Tag(name = "Roles & permissions")
class RoleController {

    private final ManageRolesUseCase manageRoles;

    RoleController(ManageRolesUseCase manageRoles) {
        this.manageRoles = manageRoles;
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('IDENTITY_ROLE_VIEW', 'IDENTITY_USER_MANAGE')")
    ApiResponse<List<RoleResponse>> list() {
        return ApiResponse.of(manageRoles.list());
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('IDENTITY_ROLE_MANAGE')")
    ApiResponse<RoleResponse> create(@Valid @RequestBody RoleRequest request) {
        return ApiResponse.of(manageRoles.create(request));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('IDENTITY_ROLE_MANAGE')")
    ApiResponse<RoleResponse> update(@PathVariable UUID id, @Valid @RequestBody RoleRequest request) {
        return ApiResponse.of(manageRoles.update(id, request));
    }

    @DeleteMapping("/roles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('IDENTITY_ROLE_MANAGE')")
    void delete(@PathVariable UUID id) {
        manageRoles.delete(id);
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAnyAuthority('IDENTITY_ROLE_VIEW', 'IDENTITY_ROLE_MANAGE')")
    ApiResponse<List<PermissionResponse>> permissions() {
        return ApiResponse.of(manageRoles.permissionCatalogue());
    }
}
