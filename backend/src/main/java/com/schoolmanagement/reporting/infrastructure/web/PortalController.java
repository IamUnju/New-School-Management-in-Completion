package com.schoolmanagement.reporting.infrastructure.web;

import com.schoolmanagement.reporting.application.dto.response.PortalResponses;
import com.schoolmanagement.reporting.application.usecase.PortalOverviewUseCase;
import com.schoolmanagement.shared.security.authorization.PortalAccess;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Parent and student portal home. Every per-student endpoint checks ownership: a parent only reaches their own
 * children, a student only themself (another school's or family's student answers 403).
 */
@RestController
@RequestMapping("/api/v1/portal")
@Tag(name = "Portal – overview")
class PortalController {

    private final PortalOverviewUseCase portal;

    PortalController(PortalOverviewUseCase portal) {
        this.portal = portal;
    }

    @GetMapping("/children")
    @PreAuthorize("hasAuthority('PORTAL_PARENT_ACCESS') or hasAuthority('PORTAL_STUDENT_ACCESS')")
    @Operation(summary = "The children of the signed-in parent (or the signed-in student), with their class this year")
    ApiResponse<List<PortalResponses.Child>> children() {
        return ApiResponse.of(portal.children());
    }

    @GetMapping("/students/{studentId}/overview")
    @PortalAccess.ParentOrSelf
    @Operation(summary = "Class, attendance this term, fee balance, examination numbers, result trend and what is coming up")
    ApiResponse<PortalResponses.ChildOverview> overview(@PathVariable UUID studentId) {
        return ApiResponse.of(portal.overview(studentId));
    }

    @GetMapping("/students/{studentId}/calendar")
    @PortalAccess.ParentOrSelf
    @Operation(summary = "Events for the child's audience, holidays and the class's examination papers between two dates")
    ApiResponse<List<PortalResponses.CalendarItem>> calendar(@PathVariable UUID studentId,
                                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.of(portal.calendar(studentId, from, to));
    }

    @GetMapping("/students/{studentId}/announcements")
    @PortalAccess.ParentOrSelf
    @Operation(summary = "Active announcements addressed to the child's family, class or grade")
    ApiResponse<List<PortalResponses.Announcement>> announcements(@PathVariable UUID studentId) {
        return ApiResponse.of(portal.announcements(studentId));
    }
}
