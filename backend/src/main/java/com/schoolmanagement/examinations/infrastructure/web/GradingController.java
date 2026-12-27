package com.schoolmanagement.examinations.infrastructure.web;

import com.schoolmanagement.examinations.application.dto.request.GradingRequests;
import com.schoolmanagement.examinations.application.dto.response.GradingResponses;
import com.schoolmanagement.examinations.application.usecase.GradingSetupUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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

/** Grading systems per education level, assessment types and weights. */
@RestController
@RequestMapping("/api/v1/examinations/grading")
@Tag(name = "Grading")
class GradingController {

    private final GradingSetupUseCase grading;

    GradingController(GradingSetupUseCase grading) {
        this.grading = grading;
    }

    @GetMapping("/systems")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ApiResponse<List<GradingResponses.GradingSystemResponse>> systems() {
        return ApiResponse.of(grading.gradingSystems());
    }

    @PutMapping("/systems/{id}")
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    @Operation(summary = "Replace the grade bands, divisions, best N subjects and positions of a grading system")
    ApiResponse<GradingResponses.GradingSystemResponse> updateSystem(@PathVariable UUID id,
                                                                     @Valid @RequestBody GradingRequests.GradingSystemRequest request) {
        return ApiResponse.of(grading.updateGradingSystem(id, request));
    }

    @GetMapping("/assessment-types")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW') or hasAuthority('EXAMINATION_MARKS_ENTER')")
    ApiResponse<List<GradingResponses.AssessmentTypeResponse>> types() {
        return ApiResponse.of(grading.assessmentTypes());
    }

    @PostMapping("/assessment-types")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    ApiResponse<GradingResponses.AssessmentTypeResponse> createType(@Valid @RequestBody GradingRequests.AssessmentTypeRequest request) {
        return ApiResponse.of(grading.createAssessmentType(request));
    }

    @PutMapping("/assessment-types/{id}")
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    @Operation(summary = "Change an assessment type's name, default weight and weight per education level")
    ApiResponse<GradingResponses.AssessmentTypeResponse> updateType(@PathVariable UUID id,
                                                                    @Valid @RequestBody GradingRequests.AssessmentTypeRequest request) {
        return ApiResponse.of(grading.updateAssessmentType(id, request));
    }

    @PostMapping("/defaults")
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    @Operation(summary = "Create the Tanzanian default grading systems and assessment types that are missing (idempotent)")
    ApiResponse<GradingResponses.SetupResponse> defaults() {
        return ApiResponse.of(grading.applyDefaults());
    }
}
