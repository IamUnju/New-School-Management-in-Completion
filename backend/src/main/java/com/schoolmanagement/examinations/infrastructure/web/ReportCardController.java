package com.schoolmanagement.examinations.infrastructure.web;

import com.schoolmanagement.examinations.application.dto.request.ResultRequests;
import com.schoolmanagement.examinations.application.dto.response.ResultResponses;
import com.schoolmanagement.examinations.application.usecase.ResultDocumentsUseCase;
import com.schoolmanagement.examinations.application.usecase.ResultsUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Report cards: details, PDF, comments, and a student's published history. */
@RestController
@Tag(name = "Report cards")
class ReportCardController {

    private final ResultsUseCase results;
    private final ResultDocumentsUseCase documents;

    ReportCardController(ResultsUseCase results, ResultDocumentsUseCase documents) {
        this.results = results;
        this.documents = documents;
    }

    @GetMapping("/api/v1/report-cards/{id}")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ApiResponse<ResultResponses.ReportCardResponse> get(@PathVariable UUID id) {
        return ApiResponse.of(results.reportCard(id));
    }

    @GetMapping("/api/v1/report-cards/{id}/pdf")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        return ExamWeb.document(documents.reportCardPdf(id), true);
    }

    @PutMapping("/api/v1/report-cards/{id}/comments")
    @PreAuthorize("hasAuthority('EXAMINATION_MARKS_ENTER') or hasAuthority('EXAMINATION_MANAGE') or hasAuthority('EXAMINATION_RESULTS_APPROVE')")
    @Operation(summary = "Write a class teacher, head teacher or subject teacher comment (empty text removes it)")
    ApiResponse<ResultResponses.ReportCardResponse> comment(@PathVariable UUID id,
                                                            @Valid @RequestBody ResultRequests.CommentRequest request) {
        return ApiResponse.of(results.comment(id, request));
    }

    @GetMapping("/api/v1/examinations/students/{studentId}/report-cards")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    @Operation(summary = "A student's published report cards, newest first")
    ApiResponse<List<ResultResponses.ReportCardResponse>> ofStudent(@PathVariable UUID studentId) {
        return ApiResponse.of(results.publishedOfStudent(studentId));
    }
}
