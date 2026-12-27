package com.schoolmanagement.identity.infrastructure.web;

import com.schoolmanagement.identity.application.dto.request.ChangePasswordRequest;
import com.schoolmanagement.identity.application.dto.response.SessionUserResponse;
import com.schoolmanagement.identity.application.usecase.AccountUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's own account. Any authenticated user. */
@RestController
@RequestMapping("/api/v1/account")
@Tag(name = "Account")
class AccountController {

    private final AccountUseCase account;

    AccountController(AccountUseCase account) {
        this.account = account;
    }

    @GetMapping("/me")
    @Operation(summary = "Current user with up-to-date roles and permissions")
    ApiResponse<SessionUserResponse> me() {
        return ApiResponse.of(account.me());
    }

    @PostMapping("/password")
    @Operation(summary = "Change my password")
    ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        account.changePassword(request.currentPassword(), request.newPassword());
        return ApiResponse.message("Password changed");
    }
}
