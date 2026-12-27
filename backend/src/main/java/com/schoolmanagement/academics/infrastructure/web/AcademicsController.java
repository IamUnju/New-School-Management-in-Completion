package com.schoolmanagement.academics.infrastructure.web;

import com.schoolmanagement.academics.application.dto.request.AssignTeacherRequest;
import com.schoolmanagement.academics.application.dto.request.CalendarItemRequest;
import com.schoolmanagement.academics.application.dto.request.CalendarRequest;
import com.schoolmanagement.academics.application.dto.request.ClassSubjectRequest;
import com.schoolmanagement.academics.application.dto.request.CombinationAssignmentRequest;
import com.schoolmanagement.academics.application.dto.request.CombinationRequest;
import com.schoolmanagement.academics.application.dto.request.CurriculumRequest;
import com.schoolmanagement.academics.application.dto.request.CurriculumSubjectRequest;
import com.schoolmanagement.academics.application.dto.request.ElectivesRequest;
import com.schoolmanagement.academics.application.dto.request.GenerateClassSubjectsRequest;
import com.schoolmanagement.academics.application.dto.request.SubjectRequest;
import com.schoolmanagement.academics.application.dto.response.CalendarResponse;
import com.schoolmanagement.academics.application.dto.response.ClassSubjectResponse;
import com.schoolmanagement.academics.application.dto.response.CombinationResponse;
import com.schoolmanagement.academics.application.dto.response.CurriculumResponse;
import com.schoolmanagement.academics.application.dto.response.SetupResultResponse;
import com.schoolmanagement.academics.application.dto.response.StudentSubjectsResponse;
import com.schoolmanagement.academics.application.dto.response.SubjectResponse;
import com.schoolmanagement.academics.application.dto.response.TeacherAssignmentResponse;
import com.schoolmanagement.academics.application.dto.response.TeacherLoadResponse;
import com.schoolmanagement.academics.application.usecase.ManageActivityCalendarUseCase;
import com.schoolmanagement.academics.application.usecase.ManageClassSubjectsUseCase;
import com.schoolmanagement.academics.application.usecase.ManageCombinationsUseCase;
import com.schoolmanagement.academics.application.usecase.ManageCurriculumUseCase;
import com.schoolmanagement.academics.application.usecase.ManageSubjectsUseCase;
import com.schoolmanagement.academics.application.usecase.SetupAcademicDefaultsUseCase;
import com.schoolmanagement.academics.application.usecase.StudentSubjectsUseCase;
import com.schoolmanagement.academics.application.usecase.TeacherAssignmentsUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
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

@RestController
@RequestMapping("/api/v1/academics")
@Tag(name = "Academics")
class AcademicsController {

    private static final String VIEW = "hasAuthority('ACADEMICS_VIEW')";
    private static final String MANAGE = "hasAuthority('ACADEMICS_MANAGE')";

    private final ManageSubjectsUseCase subjects;
    private final SetupAcademicDefaultsUseCase setup;
    private final ManageCurriculumUseCase curriculums;
    private final ManageCombinationsUseCase combinations;
    private final ManageClassSubjectsUseCase classSubjects;
    private final TeacherAssignmentsUseCase assignments;
    private final StudentSubjectsUseCase studentSubjects;
    private final ManageActivityCalendarUseCase calendars;

    AcademicsController(ManageSubjectsUseCase subjects, SetupAcademicDefaultsUseCase setup,
                        ManageCurriculumUseCase curriculums, ManageCombinationsUseCase combinations,
                        ManageClassSubjectsUseCase classSubjects, TeacherAssignmentsUseCase assignments,
                        StudentSubjectsUseCase studentSubjects, ManageActivityCalendarUseCase calendars) {
        this.subjects = subjects;
        this.setup = setup;
        this.curriculums = curriculums;
        this.combinations = combinations;
        this.classSubjects = classSubjects;
        this.assignments = assignments;
        this.studentSubjects = studentSubjects;
        this.calendars = calendars;
    }

    @PostMapping("/setup/defaults")
    @PreAuthorize(MANAGE)
    @Operation(summary = "Create the Tanzanian default subjects, curriculum and combinations that are missing")
    ApiResponse<SetupResultResponse> defaults() {
        return ApiResponse.of(setup.apply());
    }

    // ---- subjects
    @GetMapping("/subjects")
    @PreAuthorize(VIEW)
    ApiResponse<List<SubjectResponse>> subjects() {
        return ApiResponse.of(subjects.list());
    }

    @PostMapping("/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    ApiResponse<SubjectResponse> createSubject(@Valid @RequestBody SubjectRequest request) {
        return ApiResponse.of(subjects.create(request));
    }

    @PutMapping("/subjects/{id}")
    @PreAuthorize(MANAGE)
    ApiResponse<SubjectResponse> updateSubject(@PathVariable UUID id, @Valid @RequestBody SubjectRequest request) {
        return ApiResponse.of(subjects.update(id, request));
    }

    // ---- curriculums
    @GetMapping("/curriculums")
    @PreAuthorize(VIEW)
    ApiResponse<List<CurriculumResponse>> curriculums() {
        return ApiResponse.of(curriculums.list());
    }

    @GetMapping("/curriculums/{id}")
    @PreAuthorize(VIEW)
    ApiResponse<CurriculumResponse> curriculum(@PathVariable UUID id) {
        return ApiResponse.of(curriculums.get(id));
    }

    @PostMapping("/curriculums")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    ApiResponse<CurriculumResponse> createCurriculum(@Valid @RequestBody CurriculumRequest request) {
        return ApiResponse.of(curriculums.create(request));
    }

    @PutMapping("/curriculums/{id}")
    @PreAuthorize(MANAGE)
    ApiResponse<CurriculumResponse> updateCurriculum(@PathVariable UUID id, @Valid @RequestBody CurriculumRequest request) {
        return ApiResponse.of(curriculums.update(id, request));
    }

    @PutMapping("/curriculums/{id}/subjects")
    @PreAuthorize(MANAGE)
    @Operation(summary = "Add or update a subject of a grade level (compulsory or elective)")
    ApiResponse<CurriculumResponse> putCurriculumSubject(@PathVariable UUID id, @Valid @RequestBody CurriculumSubjectRequest request) {
        return ApiResponse.of(curriculums.putSubject(id, request));
    }

    @DeleteMapping("/curriculums/{id}/subjects")
    @PreAuthorize(MANAGE)
    ApiResponse<CurriculumResponse> removeCurriculumSubject(@PathVariable UUID id, @RequestParam UUID gradeLevelId,
                                                            @RequestParam UUID subjectId) {
        return ApiResponse.of(curriculums.removeSubject(id, gradeLevelId, subjectId));
    }

    // ---- combinations
    @GetMapping("/combinations")
    @PreAuthorize(VIEW)
    ApiResponse<List<CombinationResponse>> combinations() {
        return ApiResponse.of(combinations.list());
    }

    @PostMapping("/combinations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    ApiResponse<CombinationResponse> createCombination(@Valid @RequestBody CombinationRequest request) {
        return ApiResponse.of(combinations.create(request));
    }

    @PutMapping("/combinations/{id}")
    @PreAuthorize(MANAGE)
    ApiResponse<CombinationResponse> updateCombination(@PathVariable UUID id, @Valid @RequestBody CombinationRequest request) {
        return ApiResponse.of(combinations.update(id, request));
    }

    @DeleteMapping("/combinations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGE)
    void deleteCombination(@PathVariable UUID id) {
        combinations.delete(id);
    }

    // ---- class subjects
    @GetMapping("/class-subjects")
    @PreAuthorize(VIEW)
    ApiResponse<List<ClassSubjectResponse>> classSubjects(@RequestParam UUID academicYearId,
                                                          @RequestParam(required = false) UUID classId) {
        return ApiResponse.of(classSubjects.list(academicYearId, classId));
    }

    @PostMapping("/class-subjects")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    ApiResponse<ClassSubjectResponse> createClassSubject(@Valid @RequestBody ClassSubjectRequest request) {
        return ApiResponse.of(classSubjects.create(request));
    }

    @PostMapping("/class-subjects/generate")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    @Operation(summary = "Add the curriculum's compulsory subjects (and A-Level combination subjects) to the year's classes")
    ApiResponse<List<ClassSubjectResponse>> generate(@Valid @RequestBody GenerateClassSubjectsRequest request) {
        return ApiResponse.of(classSubjects.generate(request));
    }

    @PutMapping("/class-subjects/{id}")
    @PreAuthorize(MANAGE)
    ApiResponse<ClassSubjectResponse> updateClassSubject(@PathVariable UUID id, @Valid @RequestBody ClassSubjectRequest request) {
        return ApiResponse.of(classSubjects.update(id, request));
    }

    @DeleteMapping("/class-subjects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGE)
    void deleteClassSubject(@PathVariable UUID id) {
        classSubjects.delete(id);
    }

    // ---- teachers
    @GetMapping("/teachers")
    @PreAuthorize(VIEW)
    @Operation(summary = "Teachers with their assigned weekly periods in the year")
    ApiResponse<List<TeacherLoadResponse>> teachers(@RequestParam UUID academicYearId) {
        return ApiResponse.of(assignments.loads(academicYearId));
    }

    @GetMapping("/teacher-assignments")
    @PreAuthorize(VIEW)
    ApiResponse<List<TeacherAssignmentResponse>> assignments(@RequestParam UUID academicYearId,
                                                             @RequestParam(required = false) UUID employeeId,
                                                             @RequestParam(required = false) UUID classId,
                                                             @RequestParam(defaultValue = "true") boolean activeOnly) {
        return ApiResponse.of(assignments.list(academicYearId, employeeId, classId, activeOnly));
    }

    @PostMapping("/teacher-assignments")
    @PreAuthorize(MANAGE)
    @Operation(summary = "Assign a teacher to a class subject (replaces the current teacher of that term)")
    ApiResponse<List<TeacherAssignmentResponse>> assign(@Valid @RequestBody AssignTeacherRequest request) {
        return ApiResponse.of(assignments.assign(request));
    }

    @DeleteMapping("/teacher-assignments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGE)
    void endAssignment(@PathVariable UUID id) {
        assignments.end(id);
    }

    // ---- student subjects
    @GetMapping("/enrollments/{enrollmentId}/subjects")
    @PreAuthorize("hasAuthority('STUDENT_VIEW') or " + VIEW)
    ApiResponse<StudentSubjectsResponse> studentSubjects(@PathVariable UUID enrollmentId) {
        return ApiResponse.of(studentSubjects.get(enrollmentId));
    }

    @PutMapping("/enrollments/{enrollmentId}/electives")
    @PreAuthorize("hasAuthority('STUDENT_MANAGE') or " + MANAGE)
    @Operation(summary = "Replace the O-Level elective subjects chosen by a student")
    ApiResponse<StudentSubjectsResponse> electives(@PathVariable UUID enrollmentId, @Valid @RequestBody ElectivesRequest request) {
        return ApiResponse.of(studentSubjects.setElectives(enrollmentId, request.classSubjectIds()));
    }

    @PutMapping("/enrollments/{enrollmentId}/combination")
    @PreAuthorize("hasAuthority('STUDENT_MANAGE') or " + MANAGE)
    @Operation(summary = "Set the A-Level subject combination of a student's enrollment")
    ApiResponse<StudentSubjectsResponse> combination(@PathVariable UUID enrollmentId,
                                                     @RequestBody CombinationAssignmentRequest request) {
        return ApiResponse.of(studentSubjects.setCombination(enrollmentId, request.combinationId()));
    }

    // ---- academic calendar
    @GetMapping("/calendars")
    @PreAuthorize(VIEW + " or hasAuthority('EVENTS_VIEW')")
    ApiResponse<List<CalendarResponse>> calendars(@RequestParam(required = false) UUID academicYearId) {
        return ApiResponse.of(calendars.list(academicYearId));
    }

    @PostMapping("/calendars")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    ApiResponse<CalendarResponse> createCalendar(@Valid @RequestBody CalendarRequest request) {
        return ApiResponse.of(calendars.create(request));
    }

    @PutMapping("/calendars/{id}")
    @PreAuthorize(MANAGE)
    ApiResponse<CalendarResponse> renameCalendar(@PathVariable UUID id, @Valid @RequestBody CalendarRequest request) {
        return ApiResponse.of(calendars.rename(id, request));
    }

    @PostMapping("/calendars/{id}/publish")
    @PreAuthorize(MANAGE)
    ApiResponse<CalendarResponse> publish(@PathVariable UUID id) {
        return ApiResponse.of(calendars.publish(id, true));
    }

    @PostMapping("/calendars/{id}/unpublish")
    @PreAuthorize(MANAGE)
    ApiResponse<CalendarResponse> unpublish(@PathVariable UUID id) {
        return ApiResponse.of(calendars.publish(id, false));
    }

    @DeleteMapping("/calendars/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGE)
    void deleteCalendar(@PathVariable UUID id) {
        calendars.delete(id);
    }

    @PostMapping("/calendars/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    ApiResponse<CalendarResponse> addItem(@PathVariable UUID id, @Valid @RequestBody CalendarItemRequest request) {
        return ApiResponse.of(calendars.addItem(id, request));
    }

    @PutMapping("/calendars/{id}/items/{itemId}")
    @PreAuthorize(MANAGE)
    ApiResponse<CalendarResponse> updateItem(@PathVariable UUID id, @PathVariable UUID itemId,
                                             @Valid @RequestBody CalendarItemRequest request) {
        return ApiResponse.of(calendars.updateItem(id, itemId, request));
    }

    @DeleteMapping("/calendars/{id}/items/{itemId}")
    @PreAuthorize(MANAGE)
    ApiResponse<CalendarResponse> removeItem(@PathVariable UUID id, @PathVariable UUID itemId) {
        return ApiResponse.of(calendars.removeItem(id, itemId));
    }
}
