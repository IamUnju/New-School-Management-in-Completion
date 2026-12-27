package com.schoolmanagement.core.infrastructure.web;

import com.schoolmanagement.core.application.dto.request.SchoolDetailsRequest;
import com.schoolmanagement.core.application.dto.request.SettingRequest;
import com.schoolmanagement.core.application.dto.response.SchoolResponse;
import com.schoolmanagement.core.application.dto.response.SettingResponse;
import com.schoolmanagement.core.application.usecase.ManageSchoolProfileUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/core/school")
@Validated
@Tag(name = "School profile")
class SchoolProfileController {

    private final ManageSchoolProfileUseCase profile;

    SchoolProfileController(ManageSchoolProfileUseCase profile) {
        this.profile = profile;
    }

    /** Every signed-in member of the school may see its name, logo and currency. */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    ApiResponse<SchoolResponse> current() {
        return ApiResponse.of(profile.current());
    }

    @PutMapping
    @PreAuthorize("hasAuthority('CORE_SCHOOL_MANAGE')")
    ApiResponse<SchoolResponse> update(@Valid @RequestBody SchoolDetailsRequest request) {
        return ApiResponse.of(profile.update(request));
    }

    @GetMapping("/settings")
    @PreAuthorize("hasAnyAuthority('CORE_SCHOOL_VIEW', 'CORE_SCHOOL_MANAGE')")
    ApiResponse<List<SettingResponse>> settings() {
        return ApiResponse.of(profile.settings());
    }

    @PutMapping("/settings")
    @PreAuthorize("hasAuthority('CORE_SCHOOL_MANAGE')")
    ApiResponse<List<SettingResponse>> upsertSettings(@RequestBody @Size(max = 100) List<@Valid SettingRequest> settings) {
        return ApiResponse.of(profile.upsertSettings(settings));
    }
}
