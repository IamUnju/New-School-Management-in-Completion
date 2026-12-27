package com.schoolmanagement.examinations.infrastructure.web;

import com.schoolmanagement.examinations.application.dto.response.AssessmentResponses;
import com.schoolmanagement.examinations.application.dto.response.ResultResponses;
import com.schoolmanagement.examinations.application.usecase.ResultDocumentsUseCase;
import com.schoolmanagement.examinations.application.usecase.ResultsUseCase;
import com.schoolmanagement.examinations.application.usecase.StudentAssignmentsUseCase;
import com.schoolmanagement.shared.security.authorization.PortalAccess;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Parent and student portal: published results only (never drafts or approved-but-unpublished cards), report card PDFs,
 * and a read-only view of the term's assignments. Access: a parent of the student, or the student themself.
 */
@RestController
@RequestMapping("/api/v1/portal/students/{studentId}")
@Tag(name = "Portal – results and assignments")
class PortalResultsController {

    private final ResultsUseCase results;
    private final ResultDocumentsUseCase documents;
    private final StudentAssignmentsUseCase assignments;

    PortalResultsController(ResultsUseCase results, ResultDocumentsUseCase documents, StudentAssignmentsUseCase assignments) {
        this.results = results;
        this.documents = documents;
        this.assignments = assignments;
    }

    @GetMapping("/report-cards")
    @PortalAccess.ParentOrSelf
    @Operation(summary = "Published report cards with subject results, newest first (history across terms and years)")
    ApiResponse<List<ResultResponses.ReportCardResponse>> reportCards(@PathVariable UUID studentId) {
        return ApiResponse.of(results.publishedOfStudent(studentId));
    }

    @GetMapping("/report-cards/{reportCardId}/pdf")
    @PortalAccess.ParentOrSelf
    ResponseEntity<byte[]> reportCardPdf(@PathVariable UUID studentId, @PathVariable UUID reportCardId) {
        return ExamWeb.document(documents.publishedReportCardPdf(studentId, reportCardId), false);
    }

    @GetMapping("/assignments")
    @PortalAccess.ParentOrSelf
    @Operation(summary = "Assignments and tests of the student's class this term (marks once submitted)")
    ApiResponse<List<AssessmentResponses.StudentAssignment>> assignments(@PathVariable UUID studentId) {
        return ApiResponse.of(assignments.assignmentsOfStudent(studentId));
    }
}
