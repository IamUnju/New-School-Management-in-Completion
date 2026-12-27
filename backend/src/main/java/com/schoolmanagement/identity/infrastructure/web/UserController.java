package com.schoolmanagement.identity.infrastructure.web;

import com.schoolmanagement.identity.application.dto.request.AdminResetPasswordRequest;
import com.schoolmanagement.identity.application.dto.request.AssignRolesRequest;
import com.schoolmanagement.identity.application.dto.request.CreateUserRequest;
import com.schoolmanagement.identity.application.dto.request.UpdateUserRequest;
import com.schoolmanagement.identity.application.dto.response.UserResponse;
import com.schoolmanagement.identity.application.usecase.CreateUserUseCase;
import com.schoolmanagement.identity.application.usecase.SearchUsersUseCase;
import com.schoolmanagement.identity.application.usecase.UpdateUserUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageResponse;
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

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/identity/users")
@Tag(name = "Users")
class UserController {

    private final SearchUsersUseCase searchUsers;
    private final CreateUserUseCase createUser;
    private final UpdateUserUseCase updateUser;

    UserController(SearchUsersUseCase searchUsers, CreateUserUseCase createUser, UpdateUserUseCase updateUser) {
        this.searchUsers = searchUsers;
        this.createUser = createUser;
        this.updateUser = updateUser;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('IDENTITY_USER_VIEW')")
    @Operation(summary = "Search users of the current school")
    PageResponse<UserResponse> search(@RequestParam(required = false) String q,
                                      @RequestParam(required = false) Boolean active,
                                      @RequestParam(required = false) UUID roleId,
                                      Pageable pageable) {
        return searchUsers.search(q, active, roleId, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('IDENTITY_USER_VIEW')")
    ApiResponse<UserResponse> get(@PathVariable UUID id) {
        return ApiResponse.of(searchUsers.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('IDENTITY_USER_MANAGE')")
    ApiResponse<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.of(createUser.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('IDENTITY_USER_MANAGE')")
    ApiResponse<UserResponse> update(@PathVariable UUID id, @Valid @RequestBody UpdateUserRequest request) {
        return ApiResponse.of(updateUser.updateDetails(id, request));
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('IDENTITY_USER_MANAGE')")
    @Operation(summary = "Replace the user's roles (signs the user out everywhere)")
    ApiResponse<UserResponse> assignRoles(@PathVariable UUID id, @Valid @RequestBody AssignRolesRequest request) {
        return ApiResponse.of(updateUser.assignRoles(id, request.roleIds()));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('IDENTITY_USER_MANAGE')")
    ApiResponse<UserResponse> activate(@PathVariable UUID id) {
        return ApiResponse.of(updateUser.setActive(id, true));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('IDENTITY_USER_MANAGE')")
    ApiResponse<UserResponse> deactivate(@PathVariable UUID id) {
        return ApiResponse.of(updateUser.setActive(id, false));
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('IDENTITY_USER_MANAGE')")
    ApiResponse<Void> resetPassword(@PathVariable UUID id, @Valid @RequestBody AdminResetPasswordRequest request) {
        updateUser.resetPassword(id, request.newPassword());
        return ApiResponse.message("Password reset");
    }
}
