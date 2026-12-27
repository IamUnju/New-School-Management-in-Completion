package com.schoolmanagement.examinations.infrastructure.web;

import com.schoolmanagement.examinations.application.dto.request.AssessmentRequests;
import com.schoolmanagement.examinations.application.dto.response.AssessmentResponses;
import com.schoolmanagement.examinations.application.usecase.AssessmentsUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * Assessments and mark sheets. Teachers (EXAMINATION_MARKS_ENTER) work only with their own class subjects;
 * EXAMINATION_MANAGE works with all and may reopen submitted marks.
 */
@RestController
@RequestMapping("/api/v1/assessments")
@Tag(name = "Assessments and marks")
class AssessmentController {

    private static final String WORK = "hasAuthority('EXAMINATION_MARKS_ENTER') or hasAuthority('EXAMINATION_MANAGE')";

    private final AssessmentsUseCase assessments;

    AssessmentController(AssessmentsUseCase assessments) {
        this.assessments = assessments;
    }

    @GetMapping("/teaching")
    @PreAuthorize(WORK)
    @Operation(summary = "Class subjects the signed-in user works with in the term")
    ApiResponse<List<AssessmentResponses.TeachingSubject>> teaching(@RequestParam UUID termId) {
        return ApiResponse.of(assessments.teachingSubjects(termId));
    }

    @GetMapping
    @PreAuthorize(WORK)
    ApiResponse<List<AssessmentResponses.AssessmentResponse>> list(@RequestParam UUID termId,
                                                                   @RequestParam(required = false) UUID classId,
                                                                   @RequestParam(required = false) UUID classSubjectId) {
        return ApiResponse.of(assessments.list(termId, classId, classSubjectId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ApiResponse<AssessmentResponses.AssessmentResponse> get(@PathVariable UUID id) {
        return ApiResponse.of(assessments.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(WORK)
    @Operation(summary = "Create an assignment or test for an own class subject (main-examination papers come from the examination)")
    ApiResponse<AssessmentResponses.AssessmentResponse> create(@Valid @RequestBody AssessmentRequests.AssessmentRequest request) {
        return ApiResponse.of(assessments.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize(WORK)
    ApiResponse<AssessmentResponses.AssessmentResponse> update(@PathVariable UUID id,
                                                               @Valid @RequestBody AssessmentRequests.AssessmentRequest request) {
        return ApiResponse.of(assessments.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(WORK)
    void delete(@PathVariable UUID id) {
        assessments.delete(id);
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize(WORK)
    @Operation(summary = "Make the assessment visible to students (assignments then accept online submissions)")
    ApiResponse<AssessmentResponses.AssessmentResponse> publish(@PathVariable UUID id) {
        return ApiResponse.of(assessments.publish(id));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize(WORK)
    ApiResponse<AssessmentResponses.AssessmentResponse> close(@PathVariable UUID id) {
        return ApiResponse.of(assessments.close(id));
    }

    @PostMapping(path = "/{id}/attachment", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(WORK)
    @Operation(summary = "Attach a file to the assignment (PDF, picture, Word, Excel, PowerPoint or text, max 10 MB)")
    ApiResponse<AssessmentResponses.AssessmentResponse> attach(@PathVariable UUID id, @RequestPart("file") MultipartFile file) {
        return ApiResponse.of(assessments.uploadAttachment(id, ExamWeb.incoming(file)));
    }

    @GetMapping("/{id}/attachment")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    ResponseEntity<InputStreamResource> attachment(@PathVariable UUID id) {
        return ExamWeb.download(assessments.attachment(id));
    }

    @GetMapping("/{id}/submissions/{studentId}")
    @PreAuthorize(WORK)
    ResponseEntity<InputStreamResource> submission(@PathVariable UUID id, @PathVariable UUID studentId) {
        return ExamWeb.download(assessments.submission(id, studentId));
    }

    @GetMapping("/{id}/marks")
    @PreAuthorize("hasAuthority('EXAMINATION_VIEW')")
    @Operation(summary = "The mark sheet: every student of the class, with examination numbers on main-examination papers")
    ApiResponse<AssessmentResponses.MarkSheetResponse> marks(@PathVariable UUID id) {
        return ApiResponse.of(assessments.markSheet(id));
    }

    @PutMapping("/{id}/marks")
    @PreAuthorize(WORK)
    @Operation(summary = "Save draft marks (marks or competency grade, Absent or Exempt) for the rows sent")
    ApiResponse<AssessmentResponses.MarkSheetResponse> saveMarks(@PathVariable UUID id,
                                                                 @Valid @RequestBody AssessmentRequests.MarksRequest request) {
        return ApiResponse.of(assessments.saveMarks(id, request));
    }

    @PostMapping("/{id}/marks/submit")
    @PreAuthorize(WORK)
    @Operation(summary = "Submit the whole mark sheet (every student needs a mark, or Absent / Exempt)")
    ApiResponse<AssessmentResponses.MarkSheetResponse> submit(@PathVariable UUID id) {
        return ApiResponse.of(assessments.submit(id));
    }

    @PostMapping("/{id}/marks/reopen")
    @PreAuthorize("hasAuthority('EXAMINATION_MANAGE')")
    @Operation(summary = "Open submitted marks again for correction")
    ApiResponse<AssessmentResponses.MarkSheetResponse> reopen(@PathVariable UUID id) {
        return ApiResponse.of(assessments.reopen(id));
    }
}
