package com.schoolmanagement.students.infrastructure.web;

import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.students.application.dto.request.AttendanceRequest;
import com.schoolmanagement.students.application.dto.response.AttendanceRegisterResponse;
import com.schoolmanagement.students.application.usecase.TakeAttendanceUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Daily class register. Any holder of STUDENT_ATTENDANCE_TAKE may mark any class for now; restricting
 * teachers to the classes they are class teacher of arrives with HR employees (Phase 3).
 */
@RestController
@RequestMapping("/api/v1/students/attendance")
@Tag(name = "Attendance")
class AttendanceController {

    private final TakeAttendanceUseCase attendance;

    AttendanceController(TakeAttendanceUseCase attendance) {
        this.attendance = attendance;
    }

    @GetMapping("/register")
    @PreAuthorize("hasAuthority('STUDENT_ATTENDANCE_TAKE') or hasAuthority('STUDENT_ATTENDANCE_VIEW')")
    @Operation(summary = "The class register for a day (default today)")
    ApiResponse<AttendanceRegisterResponse> register(@RequestParam UUID classId,
                                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.of(attendance.register(classId, date));
    }

    @PostMapping("/register")
    @PreAuthorize("hasAuthority('STUDENT_ATTENDANCE_TAKE')")
    @Operation(summary = "Save marks for a class and day (absent students trigger StudentAbsentEvent)")
    ApiResponse<AttendanceRegisterResponse> save(@Valid @RequestBody AttendanceRequest request) {
        return ApiResponse.of(attendance.save(request));
    }
}
