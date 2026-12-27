package com.schoolmanagement.students.infrastructure.web;

import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageResponse;
import com.schoolmanagement.students.application.dto.request.AddressRequest;
import com.schoolmanagement.students.application.dto.request.AdmitStudentRequest;
import com.schoolmanagement.students.application.dto.request.ChangeStatusRequest;
import com.schoolmanagement.students.application.dto.request.LeaveSchoolRequest;
import com.schoolmanagement.students.application.dto.request.StudentDetailsRequest;
import com.schoolmanagement.students.application.dto.request.StudentPortalAccountRequest;
import com.schoolmanagement.students.application.dto.response.StudentListItem;
import com.schoolmanagement.students.application.dto.response.StudentProfileResponse;
import com.schoolmanagement.students.application.usecase.AdmitStudentUseCase;
import com.schoolmanagement.students.application.usecase.ManageStudentFilesUseCase;
import com.schoolmanagement.students.application.usecase.SearchStudentsUseCase;
import com.schoolmanagement.students.application.usecase.UpdateStudentUseCase;
import com.schoolmanagement.students.domain.model.Gender;
import com.schoolmanagement.students.domain.model.StudentStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Pageable;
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

import java.util.UUID;

/** Students: list, admission, profile, status and photo. */
@RestController
@RequestMapping("/api/v1/students")
@Tag(name = "Students")
class StudentController {

    private final SearchStudentsUseCase search;
    private final AdmitStudentUseCase admit;
    private final UpdateStudentUseCase update;
    private final ManageStudentFilesUseCase files;

    StudentController(SearchStudentsUseCase search, AdmitStudentUseCase admit, UpdateStudentUseCase update,
                      ManageStudentFilesUseCase files) {
        this.search = search;
        this.admit = admit;
        this.update = update;
        this.files = files;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    @Operation(summary = "Search students; class and enrollment come from the given (default: current) year")
    PageResponse<StudentListItem> search(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) UUID academicYearId,
                                         @RequestParam(required = false) UUID classId,
                                         @RequestParam(required = false) UUID gradeLevelId,
                                         @RequestParam(required = false) StudentStatus status,
                                         @RequestParam(required = false) Gender gender,
                                         Pageable pageable) {
        return search.search(new SearchStudentsUseCase.Filter(q, academicYearId, classId, gradeLevelId, status, gender),
                pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('STUDENT_ADMIT')")
    @Operation(summary = "Admit a student (admission number, guardians, first enrollment)")
    ApiResponse<StudentProfileResponse> admit(@Valid @RequestBody AdmitStudentRequest request) {
        return ApiResponse.of(admit.admit(request));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    ApiResponse<StudentProfileResponse> get(@PathVariable UUID id) {
        return ApiResponse.of(search.profile(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    ApiResponse<StudentProfileResponse> update(@PathVariable UUID id, @Valid @RequestBody StudentDetailsRequest request) {
        return ApiResponse.of(update.updateDetails(id, request));
    }

    @PutMapping("/{id}/address")
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    ApiResponse<StudentProfileResponse> address(@PathVariable UUID id, @Valid @RequestBody AddressRequest request) {
        return ApiResponse.of(update.updateAddress(id, request));
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    @Operation(summary = "Suspend or reinstate a student")
    ApiResponse<StudentProfileResponse> status(@PathVariable UUID id, @Valid @RequestBody ChangeStatusRequest request) {
        return ApiResponse.of(update.changeStatus(id, request));
    }

    @PostMapping("/{id}/leave")
    @PreAuthorize("hasAuthority('STUDENT_TRANSFER')")
    @Operation(summary = "Record that the student left the school (transferred out or dropped)")
    ApiResponse<StudentProfileResponse> leave(@PathVariable UUID id, @Valid @RequestBody LeaveSchoolRequest request) {
        return ApiResponse.of(update.leaveSchool(id, request));
    }

    @PostMapping("/{id}/portal-account")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('STUDENT_MANAGE') and hasAuthority('IDENTITY_USER_MANAGE')")
    @Operation(summary = "Create the student's portal login (Student role)")
    ApiResponse<StudentProfileResponse> portalAccount(@PathVariable UUID id,
                                                      @Valid @RequestBody StudentPortalAccountRequest request) {
        return ApiResponse.of(update.createPortalAccount(id, request));
    }

    @PutMapping(path = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    @Operation(summary = "Upload the student's photo (JPEG, PNG or WebP, max 5 MB)")
    ApiResponse<StudentProfileResponse> uploadPhoto(@PathVariable UUID id, @RequestPart("file") MultipartFile file) {
        files.uploadPhoto(id, Downloads.incoming(file));
        return ApiResponse.of(search.profile(id));
    }

    @GetMapping("/{id}/photo")
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    ResponseEntity<InputStreamResource> photo(@PathVariable UUID id) {
        return Downloads.inline(files.photo(id));
    }

    @DeleteMapping("/{id}/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    void deletePhoto(@PathVariable UUID id) {
        files.deletePhoto(id);
    }
}
