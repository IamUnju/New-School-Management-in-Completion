package com.schoolmanagement.communications.infrastructure.web;

import com.schoolmanagement.communications.application.usecase.OutreachUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Bulk SMS (COMMUNICATIONS_SEND) and the signed-in user's notification preferences. */
@RestController
@RequestMapping("/api/v1/communications")
@Tag(name = "Communications")
class OutreachController {

    private final OutreachUseCase outreach;

    OutreachController(OutreachUseCase outreach) {
        this.outreach = outreach;
    }

    @PostMapping("/bulk/preview")
    @PreAuthorize("hasAuthority('COMMUNICATIONS_SEND')")
    @Operation(summary = "How many people an audience reaches (by phone, de-duplicated)")
    ApiResponse<OutreachUseCase.AudiencePreview> preview(@RequestBody List<OutreachUseCase.@Valid AudienceDto> audiences) {
        return ApiResponse.of(outreach.preview(audiences));
    }

    @PostMapping("/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('COMMUNICATIONS_SEND')")
    @Operation(summary = "Queue an SMS to every parent/staff member of the audiences")
    ApiResponse<OutreachUseCase.BulkResult> send(@Valid @RequestBody OutreachUseCase.BulkRequest request) {
        return ApiResponse.of(outreach.send(request));
    }

    @GetMapping("/preferences")
    @PreAuthorize("isAuthenticated()")
    ApiResponse<List<OutreachUseCase.Preference>> preferences() {
        return ApiResponse.of(outreach.myPreferences());
    }

    @PutMapping("/preferences")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Turn SMS notification types on or off for the signed-in user")
    ApiResponse<List<OutreachUseCase.Preference>> updatePreferences(@Valid @RequestBody OutreachUseCase.PreferenceUpdate update) {
        return ApiResponse.of(outreach.updateMyPreferences(update));
    }
}
