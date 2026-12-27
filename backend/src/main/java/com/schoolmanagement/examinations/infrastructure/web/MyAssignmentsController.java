package com.schoolmanagement.examinations.infrastructure.web;

import com.schoolmanagement.examinations.application.dto.response.AssessmentResponses;
import com.schoolmanagement.examinations.application.usecase.StudentAssignmentsUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** The signed-in student's assignments and online submission (own class only). */
@RestController
@RequestMapping("/api/v1/my/assignments")
@Tag(name = "My assignments (student)")
class MyAssignmentsController {

    private final StudentAssignmentsUseCase assignments;

    MyAssignmentsController(StudentAssignmentsUseCase assignments) {
        this.assignments = assignments;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PORTAL_STUDENT_ACCESS')")
    ApiResponse<List<AssessmentResponses.StudentAssignment>> list() {
        return ApiResponse.of(assignments.myAssignments());
    }

    @PostMapping(path = "/{id}/submission", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('PORTAL_STUDENT_ACCESS')")
    @Operation(summary = "Turn in work (replaces an earlier upload) while the assignment is open")
    ApiResponse<AssessmentResponses.StudentAssignment> turnIn(@PathVariable UUID id, @RequestPart("file") MultipartFile file) {
        return ApiResponse.of(assignments.turnIn(id, ExamWeb.incoming(file)));
    }

    @GetMapping("/{id}/attachment")
    @PreAuthorize("hasAuthority('PORTAL_STUDENT_ACCESS')")
    ResponseEntity<InputStreamResource> attachment(@PathVariable UUID id) {
        return ExamWeb.download(assignments.attachment(id));
    }

    @GetMapping("/{id}/submission")
    @PreAuthorize("hasAuthority('PORTAL_STUDENT_ACCESS')")
    ResponseEntity<InputStreamResource> submission(@PathVariable UUID id) {
        return ExamWeb.download(assignments.mySubmission(id));
    }
}
