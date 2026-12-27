package com.schoolmanagement.identity.infrastructure.web;

import com.schoolmanagement.identity.application.dto.request.LoginRequest;
import com.schoolmanagement.identity.application.dto.request.OtpRequest;
import com.schoolmanagement.identity.application.dto.request.OtpVerifyRequest;
import com.schoolmanagement.identity.application.dto.request.PasswordResetConfirmRequest;
import com.schoolmanagement.identity.application.dto.request.PasswordResetRequest;
import com.schoolmanagement.identity.application.dto.request.RefreshTokenRequest;
import com.schoolmanagement.identity.application.dto.response.LoginResponse;
import com.schoolmanagement.identity.application.dto.response.OtpRequestResponse;
import com.schoolmanagement.identity.application.usecase.LoginWithPasswordUseCase;
import com.schoolmanagement.identity.application.usecase.LogoutUseCase;
import com.schoolmanagement.identity.application.usecase.OtpLoginUseCase;
import com.schoolmanagement.identity.application.usecase.PasswordResetUseCase;
import com.schoolmanagement.identity.application.usecase.RefreshSessionUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public authentication endpoints (no access token required). nginx rate limits /api/v1/auth/ too. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication")
class AuthController {

    private final LoginWithPasswordUseCase loginWithPassword;
    private final RefreshSessionUseCase refreshSession;
    private final LogoutUseCase logout;
    private final OtpLoginUseCase otpLogin;
    private final PasswordResetUseCase passwordReset;

    AuthController(LoginWithPasswordUseCase loginWithPassword, RefreshSessionUseCase refreshSession, LogoutUseCase logout,
                   OtpLoginUseCase otpLogin, PasswordResetUseCase passwordReset) {
        this.loginWithPassword = loginWithPassword;
        this.refreshSession = refreshSession;
        this.logout = logout;
        this.otpLogin = otpLogin;
        this.passwordReset = passwordReset;
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in with username or email and password")
    ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.of(loginWithPassword.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Exchange a refresh token for a new token pair (the refresh token rotates)")
    ApiResponse<LoginResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ApiResponse.of(refreshSession.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the session of a refresh token")
    ApiResponse<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        logout.logout(request.refreshToken());
        return ApiResponse.message("Signed out");
    }

    @PostMapping("/otp/request")
    @Operation(summary = "Parents: send a sign-in code by SMS")
    ApiResponse<OtpRequestResponse> requestOtp(@Valid @RequestBody OtpRequest request) {
        return ApiResponse.of(otpLogin.requestCode(request.phone()));
    }

    @PostMapping("/otp/verify")
    @Operation(summary = "Parents: sign in with the SMS code")
    ApiResponse<LoginResponse> verifyOtp(@Valid @RequestBody OtpVerifyRequest request) {
        return ApiResponse.of(otpLogin.verify(request.phone(), request.code()));
    }

    @PostMapping("/password-reset/request")
    @Operation(summary = "Send a password reset code to the phone on the account")
    ApiResponse<OtpRequestResponse> requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        return ApiResponse.of(passwordReset.request(request.identifier()));
    }

    @PostMapping("/password-reset/confirm")
    @Operation(summary = "Set a new password with the reset code")
    ApiResponse<Void> confirmPasswordReset(@Valid @RequestBody PasswordResetConfirmRequest request) {
        passwordReset.confirm(request.identifier(), request.code(), request.newPassword());
        return ApiResponse.message("Password changed. You can now sign in.");
    }
}
