package com.schoolmanagement.students.infrastructure.web;

import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.students.application.dto.request.DisciplinaryRecordRequest;
import com.schoolmanagement.students.application.dto.request.EnrollRequest;
import com.schoolmanagement.students.application.dto.request.GuardianLinkRequest;
import com.schoolmanagement.students.application.dto.request.MedicalRecordRequest;
import com.schoolmanagement.students.application.dto.request.TransferRequest;
import com.schoolmanagement.students.application.dto.request.UpdateEnrollmentRequest;
import com.schoolmanagement.students.application.dto.request.UpdateGuardianLinkRequest;
import com.schoolmanagement.students.application.dto.response.DisciplinaryRecordResponse;
import com.schoolmanagement.students.application.dto.response.DocumentResponse;
import com.schoolmanagement.students.application.dto.response.EnrollmentResponse;
import com.schoolmanagement.students.application.dto.response.GuardianLinkResponse;
import com.schoolmanagement.students.application.dto.response.MedicalRecordResponse;
import com.schoolmanagement.students.application.dto.response.StudentAttendanceResponse;
import com.schoolmanagement.students.application.dto.response.TransferResponse;
import com.schoolmanagement.students.application.usecase.ManageEnrollmentsUseCase;
import com.schoolmanagement.students.application.usecase.ManageGuardiansUseCase;
import com.schoolmanagement.students.application.usecase.ManageStudentFilesUseCase;
import com.schoolmanagement.students.application.usecase.ManageStudentRecordsUseCase;
import com.schoolmanagement.students.application.usecase.TakeAttendanceUseCase;
import com.schoolmanagement.students.domain.model.DocumentType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** The tabs of a student profile: guardians, enrollments, transfers, documents, medical, discipline, attendance. */
@RestController
@RequestMapping("/api/v1/students/{studentId}")
@Tag(name = "Student records")
class StudentRecordsController {

    private final ManageGuardiansUseCase guardians;
    private final ManageEnrollmentsUseCase enrollments;
    private final ManageStudentFilesUseCase files;
    private final ManageStudentRecordsUseCase records;
    private final TakeAttendanceUseCase attendance;

    StudentRecordsController(ManageGuardiansUseCase guardians, ManageEnrollmentsUseCase enrollments,
                             ManageStudentFilesUseCase files, ManageStudentRecordsUseCase records,
                             TakeAttendanceUseCase attendance) {
        this.guardians = guardians;
        this.enrollments = enrollments;
        this.files = files;
        this.records = records;
        this.attendance = attendance;
    }

    // ---- guardians

    @PostMapping("/guardians")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    @Operation(summary = "Link an existing or new guardian")
    ApiResponse<List<GuardianLinkResponse>> linkGuardian(@PathVariable UUID studentId,
                                                         @Valid @RequestBody GuardianLinkRequest request) {
        return ApiResponse.of(guardians.link(studentId, request));
    }

    @PutMapping("/guardians/{guardianId}")
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    @Operation(summary = "Change relationship, fee responsibility or make primary contact")
    ApiResponse<List<GuardianLinkResponse>> updateGuardian(@PathVariable UUID studentId, @PathVariable UUID guardianId,
                                                           @Valid @RequestBody UpdateGuardianLinkRequest request) {
        return ApiResponse.of(guardians.updateLink(studentId, guardianId, request));
    }

    @DeleteMapping("/guardians/{guardianId}")
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    ApiResponse<List<GuardianLinkResponse>> unlinkGuardian(@PathVariable UUID studentId, @PathVariable UUID guardianId) {
        return ApiResponse.of(guardians.unlink(studentId, guardianId));
    }

    // ---- enrollments and transfers

    @GetMapping("/enrollments")
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    ApiResponse<List<EnrollmentResponse>> enrollments(@PathVariable UUID studentId) {
        return ApiResponse.of(enrollments.history(studentId));
    }

    @PostMapping("/enrollments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('STUDENT_ADMIT')")
    @Operation(summary = "Enroll or re-admit the student in a class")
    ApiResponse<List<EnrollmentResponse>> enroll(@PathVariable UUID studentId, @Valid @RequestBody EnrollRequest request) {
        return ApiResponse.of(enrollments.enroll(studentId, request));
    }

    @PutMapping("/enrollments/{enrollmentId}")
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    ApiResponse<List<EnrollmentResponse>> updateEnrollment(@PathVariable UUID studentId, @PathVariable UUID enrollmentId,
                                                           @Valid @RequestBody UpdateEnrollmentRequest request) {
        return ApiResponse.of(enrollments.update(studentId, enrollmentId, request));
    }

    @GetMapping("/transfers")
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    ApiResponse<List<TransferResponse>> transfers(@PathVariable UUID studentId) {
        return ApiResponse.of(enrollments.transfers(studentId));
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('STUDENT_TRANSFER')")
    @Operation(summary = "Move the student to another class of the same year")
    ApiResponse<List<TransferResponse>> transfer(@PathVariable UUID studentId, @Valid @RequestBody TransferRequest request) {
        return ApiResponse.of(enrollments.transfer(studentId, request));
    }

    // ---- documents

    @GetMapping("/documents")
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    ApiResponse<List<DocumentResponse>> documents(@PathVariable UUID studentId) {
        return ApiResponse.of(files.documents(studentId));
    }

    @PostMapping(path = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    @Operation(summary = "Upload a document (PDF or image, max 10 MB)")
    ApiResponse<DocumentResponse> upload(@PathVariable UUID studentId, @RequestParam DocumentType documentType,
                                         @RequestPart("file") MultipartFile file) {
        return ApiResponse.of(files.uploadDocument(studentId, documentType, Downloads.incoming(file)));
    }

    @GetMapping("/documents/{documentId}")
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    ResponseEntity<InputStreamResource> download(@PathVariable UUID studentId, @PathVariable UUID documentId) {
        return Downloads.attachment(files.document(studentId, documentId));
    }

    @DeleteMapping("/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('STUDENT_MANAGE')")
    void deleteDocument(@PathVariable UUID studentId, @PathVariable UUID documentId) {
        files.deleteDocument(studentId, documentId);
    }

    // ---- medical

    @GetMapping("/medical-records")
    @PreAuthorize("hasAuthority('STUDENT_MEDICAL_VIEW')")
    ApiResponse<List<MedicalRecordResponse>> medical(@PathVariable UUID studentId) {
        return ApiResponse.of(records.medicalRecords(studentId));
    }

    @PostMapping("/medical-records")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('STUDENT_MANAGE') and hasAuthority('STUDENT_MEDICAL_VIEW')")
    ApiResponse<MedicalRecordResponse> addMedical(@PathVariable UUID studentId,
                                                  @Valid @RequestBody MedicalRecordRequest request) {
        return ApiResponse.of(records.addMedical(studentId, request));
    }

    @PutMapping("/medical-records/{recordId}")
    @PreAuthorize("hasAuthority('STUDENT_MANAGE') and hasAuthority('STUDENT_MEDICAL_VIEW')")
    ApiResponse<MedicalRecordResponse> updateMedical(@PathVariable UUID studentId, @PathVariable UUID recordId,
                                                     @Valid @RequestBody MedicalRecordRequest request) {
        return ApiResponse.of(records.updateMedical(studentId, recordId, request));
    }

    @DeleteMapping("/medical-records/{recordId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('STUDENT_MANAGE') and hasAuthority('STUDENT_MEDICAL_VIEW')")
    void deleteMedical(@PathVariable UUID studentId, @PathVariable UUID recordId) {
        records.deleteMedical(studentId, recordId);
    }

    // ---- discipline

    @GetMapping("/disciplinary-records")
    @PreAuthorize("hasAuthority('STUDENT_VIEW')")
    ApiResponse<List<DisciplinaryRecordResponse>> discipline(@PathVariable UUID studentId) {
        return ApiResponse.of(records.disciplinaryRecords(studentId));
    }

    @PostMapping("/disciplinary-records")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('STUDENT_DISCIPLINE_MANAGE')")
    ApiResponse<DisciplinaryRecordResponse> addDiscipline(@PathVariable UUID studentId,
                                                          @Valid @RequestBody DisciplinaryRecordRequest request) {
        return ApiResponse.of(records.addDisciplinary(studentId, request));
    }

    @PutMapping("/disciplinary-records/{recordId}")
    @PreAuthorize("hasAuthority('STUDENT_DISCIPLINE_MANAGE')")
    ApiResponse<DisciplinaryRecordResponse> updateDiscipline(@PathVariable UUID studentId, @PathVariable UUID recordId,
                                                             @Valid @RequestBody DisciplinaryRecordRequest request) {
        return ApiResponse.of(records.updateDisciplinary(studentId, recordId, request));
    }

    @DeleteMapping("/disciplinary-records/{recordId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('STUDENT_DISCIPLINE_MANAGE')")
    void deleteDiscipline(@PathVariable UUID studentId, @PathVariable UUID recordId) {
        records.deleteDisciplinary(studentId, recordId);
    }

    // ---- attendance

    @GetMapping("/attendance")
    @PreAuthorize("hasAuthority('STUDENT_ATTENDANCE_VIEW')")
    ApiResponse<StudentAttendanceResponse> attendance(@PathVariable UUID studentId,
                                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.of(attendance.forStudent(studentId, from, to));
    }
}
