package com.schoolmanagement.audit.infrastructure.web;

import com.schoolmanagement.audit.application.dto.response.ActivityLogResponse;
import com.schoolmanagement.audit.application.usecase.SearchActivityLogsUseCase;
import com.schoolmanagement.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/audit/activity-logs")
@Tag(name = "Audit")
class ActivityLogController {

    private final SearchActivityLogsUseCase searchActivityLogs;

    ActivityLogController(SearchActivityLogsUseCase searchActivityLogs) {
        this.searchActivityLogs = searchActivityLogs;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AUDIT_VIEW')")
    @Operation(summary = "Search the audit trail of the current school")
    PageResponse<ActivityLogResponse> search(@RequestParam(required = false) String module,
                                             @RequestParam(required = false) String entityType,
                                             @RequestParam(required = false) UUID entityId,
                                             @RequestParam(required = false) UUID userId,
                                             @RequestParam(required = false) String action,
                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
                                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
                                             Pageable pageable) {
        return searchActivityLogs.search(
                new SearchActivityLogsUseCase.Criteria(module, entityType, entityId, userId, action, from, to), pageable);
    }
}
