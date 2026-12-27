package com.schoolmanagement.timetable.infrastructure.web;

import com.schoolmanagement.shared.security.authorization.PortalAccess;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.timetable.application.dto.response.TimetableGridResponse;
import com.schoolmanagement.timetable.application.usecase.TimetableViewUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Parent and student portal: the published weekly timetable of the student's class. */
@RestController
@Tag(name = "Portal – timetable")
class PortalTimetableController {

    private final TimetableViewUseCase views;

    PortalTimetableController(TimetableViewUseCase views) {
        this.views = views;
    }

    @GetMapping("/api/v1/portal/students/{studentId}/timetable")
    @PortalAccess.ParentOrSelf
    @Operation(summary = "The published timetable of the student's class for the current term")
    ApiResponse<TimetableGridResponse> timetable(@PathVariable UUID studentId) {
        return ApiResponse.of(views.ofStudent(studentId));
    }
}
