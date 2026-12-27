package com.schoolmanagement.examinations.infrastructure.web;

import com.schoolmanagement.examinations.application.dto.request.ClearanceRulesRequest;
import com.schoolmanagement.examinations.application.dto.request.ExaminationRequest;
import com.schoolmanagement.examinations.application.dto.request.ExaminationStatusRequest;
import com.schoolmanagement.examinations.application.dto.request.OverrideRequest;
import com.schoolmanagement.examinations.application.dto.request.ReviewDecisionRequest;
import com.schoolmanagement.examinations.application.dto.response.CandidateResponse;
import com.schoolmanagement.examinations.application.dto.response.EvaluationResponse;
import com.schoolmanagement.examinations.application.dto.response.ExaminationNumberResponse;
import com.schoolmanagement.examinations.application.dto.response.ExaminationResponse;
import com.schoolmanagement.examinations.application.usecase.ExaminationNumbersUseCase;
import com.schoolmanagement.examinations.application.usecase.ManageExaminationsUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Examinations, fee clearance rules and examination numbers. */
@RestController
@RequestMapping("/api/v1/examinations")
@Tag(name = "Examinations")
class ExaminationController {

    private final ManageExaminationsUseCase examinations;
    private final ExaminationNumbersUseCase numbers;

    ExaminationController(ManageExaminationsUseCase examinations, ExaminationNumbersUseCase numbers) {
        this.examinations = examinations;
        this.numbers = numbers;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ApiResponse<List<ExaminationResponse>> list(@RequestParam(required = false) UUID academicYearId,
                                                @RequestParam(required = false) UUID termId) {
        return ApiResponse.of(examinations.list(academicYearId, termId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ApiResponse<ExaminationResponse> get(@PathVariable UUID id) {
        return ApiResponse.of(examinations.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    @Operation(summary = "Create a PLANNED examination (general clearance rule: 100% paid, arrears included)")
    ApiResponse<ExaminationResponse> create(@Valid @RequestBody ExaminationRequest request) {
        return ApiResponse.of(examinations.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    ApiResponse<ExaminationResponse> update(@PathVariable UUID id, @Valid @RequestBody ExaminationRequest request) {
        return ApiResponse.of(examinations.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    void delete(@PathVariable UUID id) {
        examinations.delete(id);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    @Operation(summary = "Move to the next status; opening registration issues numbers to every cleared student")
    ApiResponse<ExaminationResponse> status(@PathVariable UUID id, @Valid @RequestBody ExaminationStatusRequest request) {
        return ApiResponse.of(examinations.changeStatus(id, request.status()));
    }

    @PutMapping("/{id}/clearance-rules")
    @PreAuthorize("hasAuthority('EXAMINATION_CLEARANCE_MANAGE')")
    @Operation(summary = "Replace the fee clearance rules (grade-level rules first, else the general rule)")
    ApiResponse<ExaminationResponse> rules(@PathVariable UUID id, @Valid @RequestBody ClearanceRulesRequest request) {
        return ApiResponse.of(examinations.replaceRules(id, request));
    }

    @PostMapping("/{id}/re-evaluate")
    @PreAuthorize("hasAuthority('EXAMINATION_CLEARANCE_MANAGE') or hasAuthority('EXAMINATION_NUMBER_OVERRIDE')")
    @Operation(summary = "Check every student's fees again and issue numbers to those now cleared")
    ApiResponse<EvaluationResponse> reevaluate(@PathVariable UUID id) {
        return ApiResponse.of(examinations.reevaluate(id));
    }

    @GetMapping("/{id}/candidates")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    PageResponse<CandidateResponse> candidates(@PathVariable UUID id, @RequestParam(required = false) UUID classId,
                                               @RequestParam(defaultValue = "ALL") ExaminationNumbersUseCase.CandidateFilter filter,
                                               @RequestParam(required = false) String q,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "50") int size) {
        return numbers.candidates(id, classId, filter, q, page, size);
    }

    @PostMapping("/{id}/numbers/override")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EXAMINATION_NUMBER_OVERRIDE')")
    @Operation(summary = "Issue a number by manual override, whatever the fee status (reason required, audited)")
    ApiResponse<ExaminationNumberResponse> override(@PathVariable UUID id, @Valid @RequestBody OverrideRequest request) {
        return ApiResponse.of(numbers.override(id, request.studentId(), request.reason()));
    }

    @GetMapping("/numbers/review")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ApiResponse<List<ExaminationNumberResponse>> awaitingReview() {
        return ApiResponse.of(numbers.awaitingReview());
    }

    @PutMapping("/numbers/{numberId}/review")
    @PreAuthorize("hasAuthority('EXAMINATION_NUMBER_OVERRIDE')")
    @Operation(summary = "Keep or cancel a number flagged after a payment reversal")
    ApiResponse<ExaminationNumberResponse> review(@PathVariable UUID numberId, @Valid @RequestBody ReviewDecisionRequest request) {
        return ApiResponse.of(numbers.review(numberId, request));
    }

    @GetMapping("/students/{studentId}/numbers")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ApiResponse<List<ExaminationNumberResponse>> ofStudent(@PathVariable UUID studentId) {
        return ApiResponse.of(numbers.ofStudent(studentId));
    }
}
