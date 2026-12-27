package com.schoolmanagement.core.infrastructure.web;

import com.schoolmanagement.core.application.dto.request.AcademicYearRequest;
import com.schoolmanagement.core.application.dto.request.TermRequest;
import com.schoolmanagement.core.application.dto.response.AcademicYearResponse;
import com.schoolmanagement.core.application.usecase.ManageAcademicCalendarUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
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

@RestController
@RequestMapping("/api/v1/core")
@Tag(name = "Academic calendar")
class AcademicCalendarController {

    private final ManageAcademicCalendarUseCase calendar;

    AcademicCalendarController(ManageAcademicCalendarUseCase calendar) {
        this.calendar = calendar;
    }

    @GetMapping("/academic-years")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_VIEW')")
    ApiResponse<List<AcademicYearResponse>> list() {
        return ApiResponse.of(calendar.list());
    }

    @PostMapping("/academic-years")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<AcademicYearResponse> create(@Valid @RequestBody AcademicYearRequest request) {
        return ApiResponse.of(calendar.create(request));
    }

    @PutMapping("/academic-years/{id}")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<AcademicYearResponse> update(@PathVariable UUID id, @Valid @RequestBody AcademicYearRequest request) {
        return ApiResponse.of(calendar.update(id, request));
    }

    @PostMapping("/academic-years/{id}/activate")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<AcademicYearResponse> activate(@PathVariable UUID id) {
        return ApiResponse.of(calendar.activate(id));
    }

    @PostMapping("/academic-years/{id}/close")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<AcademicYearResponse> close(@PathVariable UUID id) {
        return ApiResponse.of(calendar.close(id));
    }

    @PostMapping("/academic-years/{id}/terms")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<AcademicYearResponse> addTerm(@PathVariable UUID id, @Valid @RequestBody TermRequest request) {
        return ApiResponse.of(calendar.addTerm(id, request));
    }

    @PutMapping("/terms/{termId}")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<AcademicYearResponse> updateTerm(@PathVariable UUID termId, @Valid @RequestBody TermRequest request) {
        return ApiResponse.of(calendar.updateTerm(termId, request));
    }

    @PostMapping("/terms/{termId}/activate")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<AcademicYearResponse> activateTerm(@PathVariable UUID termId) {
        return ApiResponse.of(calendar.activateTerm(termId));
    }

    @PostMapping("/terms/{termId}/close")
    @PreAuthorize("hasAuthority('CORE_ACADEMIC_STRUCTURE_MANAGE')")
    ApiResponse<AcademicYearResponse> closeTerm(@PathVariable UUID termId) {
        return ApiResponse.of(calendar.closeTerm(termId));
    }
}
