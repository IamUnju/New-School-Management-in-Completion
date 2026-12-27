package com.schoolmanagement.hr.infrastructure.web;

import com.schoolmanagement.hr.application.dto.request.HrRequests;
import com.schoolmanagement.hr.application.dto.response.HrResponses;
import com.schoolmanagement.hr.application.usecase.EmployeeRecordsUseCase;
import com.schoolmanagement.hr.application.usecase.LeaveUseCase;
import com.schoolmanagement.hr.application.usecase.StaffAttendanceUseCase;
import com.schoolmanagement.hr.domain.model.LeaveStatus;
import com.schoolmanagement.shared.storage.UploadedFiles;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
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

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Contracts, qualifications, documents, staff attendance and leave. */
@RestController
@RequestMapping("/api/v1/hr")
@Tag(name = "HR records, attendance and leave")
class HrRecordsController {

    private final EmployeeRecordsUseCase records;
    private final StaffAttendanceUseCase attendance;
    private final LeaveUseCase leave;

    HrRecordsController(EmployeeRecordsUseCase records, StaffAttendanceUseCase attendance, LeaveUseCase leave) {
        this.records = records;
        this.attendance = attendance;
        this.leave = leave;
    }

    // ---- contracts

    @GetMapping("/employees/{id}/contracts")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW')")
    ApiResponse<List<HrResponses.ContractResponse>> contracts(@PathVariable UUID id) {
        return ApiResponse.of(records.contracts(id));
    }

    @PostMapping("/employees/{id}/contracts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    @Operation(summary = "Add a contract; the active contract ends the day before the new one starts")
    ApiResponse<HrResponses.ContractResponse> addContract(@PathVariable UUID id, @Valid @RequestBody HrRequests.ContractRequest request) {
        return ApiResponse.of(records.addContract(id, request));
    }

    @PostMapping("/employees/{id}/contracts/{contractId}/end")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<HrResponses.ContractResponse> endContract(@PathVariable UUID id, @PathVariable UUID contractId,
                                                          @Valid @RequestBody HrRequests.EndContractRequest request) {
        return ApiResponse.of(records.endContract(id, contractId, request));
    }

    @GetMapping("/contracts/expiring")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW')")
    @Operation(summary = "Active contracts ending within 60 days")
    ApiResponse<List<HrResponses.ExpiringContract>> expiring() {
        return ApiResponse.of(records.expiring());
    }

    // ---- qualifications

    @GetMapping("/employees/{id}/qualifications")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW')")
    ApiResponse<List<HrResponses.QualificationResponse>> qualifications(@PathVariable UUID id) {
        return ApiResponse.of(records.qualifications(id));
    }

    @PostMapping("/employees/{id}/qualifications")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<HrResponses.QualificationResponse> addQualification(@PathVariable UUID id,
                                                                    @Valid @RequestBody HrRequests.QualificationRequest request) {
        return ApiResponse.of(records.addQualification(id, request));
    }

    @DeleteMapping("/employees/{id}/qualifications/{qualificationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    void deleteQualification(@PathVariable UUID id, @PathVariable UUID qualificationId) {
        records.deleteQualification(id, qualificationId);
    }

    // ---- documents

    @GetMapping("/employees/{id}/documents")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW')")
    ApiResponse<List<HrResponses.DocumentResponse>> documents(@PathVariable UUID id) {
        return ApiResponse.of(records.documents(id));
    }

    @PostMapping(path = "/employees/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    @Operation(summary = "Upload a document (PDF, picture, Word, Excel or text; max 10 MB)")
    ApiResponse<HrResponses.DocumentResponse> upload(@PathVariable UUID id, @RequestParam(defaultValue = "OTHER") String documentType,
                                                     @RequestPart("file") MultipartFile file) {
        try {
            return ApiResponse.of(records.upload(id, documentType,
                    new UploadedFiles.Incoming(file.getOriginalFilename(), file.getSize(), file.getInputStream())));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @GetMapping("/employees/{id}/documents/{documentId}")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW')")
    ResponseEntity<InputStreamResource> download(@PathVariable UUID id, @PathVariable UUID documentId) {
        UploadedFiles.Download file = records.download(id, documentId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(new InputStreamResource(file.content()));
    }

    @DeleteMapping("/employees/{id}/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    void deleteDocument(@PathVariable UUID id, @PathVariable UUID documentId) {
        records.deleteDocument(id, documentId);
    }

    // ---- staff attendance

    @GetMapping("/attendance")
    @PreAuthorize("hasAuthority('HR_ATTENDANCE_MANAGE') or hasAuthority('HR_EMPLOYEE_VIEW')")
    ApiResponse<HrResponses.AttendanceRegister> register(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.of(attendance.register(date));
    }

    @PutMapping("/attendance")
    @PreAuthorize("hasAuthority('HR_ATTENDANCE_MANAGE')")
    @Operation(summary = "Record the day's staff attendance (rows sent only)")
    ApiResponse<HrResponses.AttendanceRegister> saveAttendance(@Valid @RequestBody HrRequests.AttendanceRequest request) {
        return ApiResponse.of(attendance.save(request));
    }

    @GetMapping("/attendance/summary")
    @PreAuthorize("hasAuthority('HR_ATTENDANCE_MANAGE') or hasAuthority('HR_EMPLOYEE_VIEW')")
    ApiResponse<HrResponses.AttendanceSummary> summary(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.of(attendance.summary(from, to));
    }

    // ---- leave

    @GetMapping("/leave-types")
    @PreAuthorize("isAuthenticated()")
    ApiResponse<List<HrResponses.LeaveTypeResponse>> leaveTypes() {
        return ApiResponse.of(leave.types());
    }

    @PostMapping("/leave-types")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<HrResponses.LeaveTypeResponse> createLeaveType(@Valid @RequestBody HrRequests.LeaveTypeRequest request) {
        return ApiResponse.of(leave.createType(request));
    }

    @PutMapping("/leave-types/{id}")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    ApiResponse<HrResponses.LeaveTypeResponse> updateLeaveType(@PathVariable UUID id, @Valid @RequestBody HrRequests.LeaveTypeRequest request) {
        return ApiResponse.of(leave.updateType(id, request));
    }

    @PostMapping("/leave-types/defaults")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_MANAGE')")
    @Operation(summary = "Create the default leave types that do not exist yet")
    ApiResponse<List<HrResponses.LeaveTypeResponse>> leaveDefaults() {
        return ApiResponse.of(leave.createDefaults());
    }

    @GetMapping("/leave-requests")
    @PreAuthorize("hasAuthority('HR_LEAVE_APPROVE') or hasAuthority('HR_EMPLOYEE_VIEW')")
    PageResponse<HrResponses.LeaveRequestResponse> leaveRequests(@RequestParam(required = false) LeaveStatus status,
                                                                 @RequestParam(required = false) UUID employeeId, Pageable pageable) {
        return leave.search(status, employeeId, pageable);
    }

    @PostMapping("/leave-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Request leave (for yourself; HR may record it for any employee)")
    ApiResponse<HrResponses.LeaveRequestResponse> requestLeave(@Valid @RequestBody HrRequests.LeaveInput request) {
        return ApiResponse.of(leave.request(request));
    }

    @PostMapping("/leave-requests/{id}/approve")
    @PreAuthorize("hasAuthority('HR_LEAVE_APPROVE')")
    ApiResponse<HrResponses.LeaveRequestResponse> approve(@PathVariable UUID id, @Valid @RequestBody(required = false) HrRequests.DecisionRequest request) {
        return ApiResponse.of(leave.approve(id, request == null ? null : request.note()));
    }

    @PostMapping("/leave-requests/{id}/reject")
    @PreAuthorize("hasAuthority('HR_LEAVE_APPROVE')")
    ApiResponse<HrResponses.LeaveRequestResponse> reject(@PathVariable UUID id, @Valid @RequestBody HrRequests.DecisionRequest request) {
        return ApiResponse.of(leave.reject(id, request.note()));
    }

    @PostMapping("/leave-requests/{id}/cancel")
    @PreAuthorize("isAuthenticated()")
    ApiResponse<HrResponses.LeaveRequestResponse> cancel(@PathVariable UUID id) {
        return ApiResponse.of(leave.cancel(id));
    }

    @GetMapping("/employees/{id}/leave-balances")
    @PreAuthorize("hasAuthority('HR_EMPLOYEE_VIEW') or hasAuthority('HR_LEAVE_APPROVE')")
    ApiResponse<List<HrResponses.LeaveBalance>> balances(@PathVariable UUID id, @RequestParam int year) {
        return ApiResponse.of(leave.balances(id, year));
    }

    @GetMapping("/my/leave")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "The signed-in employee's leave balances and requests for a year")
    ApiResponse<HrResponses.MyLeave> myLeave(@RequestParam int year) {
        return ApiResponse.of(leave.mine(year));
    }
}
