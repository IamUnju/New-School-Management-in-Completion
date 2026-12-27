package com.schoolmanagement.core.infrastructure.web;

import com.schoolmanagement.core.application.dto.request.OnboardSchoolRequest;
import com.schoolmanagement.core.application.dto.response.OnboardSchoolResponse;
import com.schoolmanagement.core.application.dto.response.SchoolResponse;
import com.schoolmanagement.core.application.usecase.ManageSchoolsUseCase;
import com.schoolmanagement.core.application.usecase.OnboardSchoolUseCase;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Year;
import java.util.Map;
import java.util.UUID;

/** Platform administration: register and manage schools. Super Administrator only. */
@RestController
@RequestMapping("/api/v1/platform/schools")
@PreAuthorize("hasAuthority('SYSTEM_ADMINISTRATION')")
@Tag(name = "Platform: schools")
class PlatformSchoolController {

    private final ManageSchoolsUseCase manageSchools;
    private final OnboardSchoolUseCase onboardSchool;

    PlatformSchoolController(ManageSchoolsUseCase manageSchools, OnboardSchoolUseCase onboardSchool) {
        this.manageSchools = manageSchools;
        this.onboardSchool = onboardSchool;
    }

    @GetMapping
    PageResponse<SchoolResponse> search(@RequestParam(required = false) String q,
                                        @RequestParam(required = false) Boolean active, Pageable pageable) {
        return manageSchools.search(q, active, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a school with Tanzanian defaults, its first year and its administrator")
    ApiResponse<OnboardSchoolResponse> onboard(@Valid @RequestBody OnboardSchoolRequest request) {
        return ApiResponse.of(onboardSchool.onboard(request));
    }

    @GetMapping("/code-availability")
    ApiResponse<Map<String, Boolean>> codeAvailability(@RequestParam String code) {
        return ApiResponse.of(Map.of("available", manageSchools.isCodeAvailable(code)));
    }

    @GetMapping("/suggested-calendar")
    @Operation(summary = "A two-term calendar suggestion for the setup wizard")
    ApiResponse<Map<String, Object>> suggestedCalendar(@RequestParam(required = false) Integer year) {
        return ApiResponse.of(OnboardSchoolUseCase.suggestedCalendar(year == null ? Year.now().getValue() : year));
    }

    @PostMapping("/{id}/suspend")
    ApiResponse<SchoolResponse> suspend(@PathVariable UUID id) {
        return ApiResponse.of(manageSchools.setActive(id, false));
    }

    @PostMapping("/{id}/reactivate")
    ApiResponse<SchoolResponse> reactivate(@PathVariable UUID id) {
        return ApiResponse.of(manageSchools.setActive(id, true));
    }
}
