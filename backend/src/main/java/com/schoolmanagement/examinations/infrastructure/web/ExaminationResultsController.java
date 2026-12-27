package com.schoolmanagement.examinations.infrastructure.web;

import com.schoolmanagement.examinations.application.dto.request.AssessmentRequests;
import com.schoolmanagement.examinations.application.dto.request.ResultRequests;
import com.schoolmanagement.examinations.application.dto.response.AssessmentResponses;
import com.schoolmanagement.examinations.application.dto.response.ResultResponses;
import com.schoolmanagement.examinations.application.usecase.ExaminationPapersUseCase;
import com.schoolmanagement.examinations.application.usecase.ResultComputationService;
import com.schoolmanagement.examinations.application.usecase.ResultDocumentsUseCase;
import com.schoolmanagement.examinations.application.usecase.ResultsUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

/** Subjects, papers and schedule of an examination; result computation, approval, publication and documents. */
@RestController
@RequestMapping("/api/v1/examinations/{examinationId}")
@Tag(name = "Examination papers and results")
class ExaminationResultsController {

    private final ExaminationPapersUseCase papers;
    private final ResultComputationService computation;
    private final ResultsUseCase results;
    private final ResultDocumentsUseCase documents;

    ExaminationResultsController(ExaminationPapersUseCase papers, ResultComputationService computation,
                                 ResultsUseCase results, ResultDocumentsUseCase documents) {
        this.papers = papers;
        this.computation = computation;
        this.results = results;
        this.documents = documents;
    }

    // ---- subjects, papers, schedule

    @GetMapping("/subjects")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ApiResponse<List<AssessmentResponses.ExaminationSubjectResponse>> subjects(@PathVariable UUID examinationId) {
        return ApiResponse.of(papers.subjects(examinationId));
    }

    @PutMapping("/subjects")
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    @Operation(summary = "Replace the subjects sat (maximum and pass marks)")
    ApiResponse<List<AssessmentResponses.ExaminationSubjectResponse>> replaceSubjects(
            @PathVariable UUID examinationId, @Valid @RequestBody AssessmentRequests.ExaminationSubjectsRequest request) {
        return ApiResponse.of(papers.replaceSubjects(examinationId, request));
    }

    @PostMapping("/papers")
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    @Operation(summary = "Create the missing papers: one per class that studies each subject (re-running never duplicates)")
    ApiResponse<AssessmentResponses.PapersResponse> generatePapers(@PathVariable UUID examinationId) {
        return ApiResponse.of(papers.generatePapers(examinationId));
    }

    @GetMapping("/schedule")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ApiResponse<List<AssessmentResponses.ScheduleResponse>> schedule(@PathVariable UUID examinationId,
                                                                     @RequestParam(required = false) UUID classId) {
        return ApiResponse.of(papers.schedule(examinationId, classId));
    }

    @PostMapping("/schedule")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    @Operation(summary = "Add a sitting (a class or room cannot sit two papers at once)")
    ApiResponse<AssessmentResponses.ScheduleResponse> addSitting(@PathVariable UUID examinationId,
                                                                 @Valid @RequestBody AssessmentRequests.ScheduleRequest request) {
        return ApiResponse.of(papers.addSitting(examinationId, request));
    }

    @PutMapping("/schedule/{scheduleId}")
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    ApiResponse<AssessmentResponses.ScheduleResponse> updateSitting(@PathVariable UUID examinationId, @PathVariable UUID scheduleId,
                                                                    @Valid @RequestBody AssessmentRequests.ScheduleRequest request) {
        return ApiResponse.of(papers.updateSitting(examinationId, scheduleId, request));
    }

    @DeleteMapping("/schedule/{scheduleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    void deleteSitting(@PathVariable UUID examinationId, @PathVariable UUID scheduleId) {
        papers.deleteSitting(examinationId, scheduleId);
    }

    // ---- results

    @GetMapping("/results")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    @Operation(summary = "Result status per class (papers submitted, computed, approved, published)")
    ApiResponse<ResultResponses.ResultsOverview> overview(@PathVariable UUID examinationId) {
        return ApiResponse.of(results.overview(examinationId));
    }

    @PostMapping("/results/compute")
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE') or hasAuthority('EXAMINATION_RESULTS_APPROVE')")
    @Operation(summary = "Compute (or recompute) subject results and report cards from submitted marks")
    ApiResponse<ResultResponses.ComputationResponse> compute(@PathVariable UUID examinationId) {
        return ApiResponse.of(computation.compute(examinationId));
    }

    @GetMapping("/results/classes/{classId}")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    @Operation(summary = "Class broadsheet: every student's subject results, average, division and position")
    ApiResponse<ResultResponses.Broadsheet> broadsheet(@PathVariable UUID examinationId, @PathVariable UUID classId) {
        return ApiResponse.of(results.broadsheet(examinationId, classId));
    }

    @GetMapping("/results/classes/{classId}/broadsheet.xlsx")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ResponseEntity<byte[]> broadsheetExcel(@PathVariable UUID examinationId, @PathVariable UUID classId) {
        return ExamWeb.document(documents.broadsheetExcel(examinationId, classId), false);
    }

    @GetMapping("/results/classes/{classId}/report-cards.pdf")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    @Operation(summary = "All report cards of a class in one PDF")
    ResponseEntity<byte[]> classReportCards(@PathVariable UUID examinationId, @PathVariable UUID classId) {
        return ExamWeb.document(documents.classReportCardsPdf(examinationId, classId), true);
    }

    @PostMapping("/results/classes/{classId}/approve")
    @PreAuthorize("hasAuthority('EXAMINATION_RESULTS_APPROVE')")
    ApiResponse<ResultResponses.ResultsOverview> approve(@PathVariable UUID examinationId, @PathVariable UUID classId) {
        return ApiResponse.of(results.approveClass(examinationId, classId));
    }

    @PostMapping("/results/classes/{classId}/reject")
    @PreAuthorize("hasAuthority('EXAMINATION_RESULTS_APPROVE')")
    @Operation(summary = "Send a class's results back for correction (reason required)")
    ApiResponse<ResultResponses.ResultsOverview> reject(@PathVariable UUID examinationId, @PathVariable UUID classId,
                                                        @Valid @RequestBody ResultRequests.RejectRequest request) {
        return ApiResponse.of(results.rejectClass(examinationId, classId, request.reason()));
    }

    @PostMapping("/results/publish")
    @PreAuthorize("hasAuthority('EXAMINATION_RESULTS_PUBLISH')")
    @Operation(summary = "Publish the examination's results (every class approved); parents are notified by SMS")
    ApiResponse<ResultResponses.ResultsOverview> publish(@PathVariable UUID examinationId) {
        return ApiResponse.of(results.publish(examinationId));
    }
}
