package com.schoolmanagement.students.infrastructure.web;

import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.students.application.dto.request.PromotionRequest;
import com.schoolmanagement.students.application.dto.response.PromotionPreviewResponse;
import com.schoolmanagement.students.application.dto.response.PromotionResultResponse;
import com.schoolmanagement.students.application.usecase.PromoteStudentsUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/students/promotions")
@Tag(name = "Promotion")
class PromotionController {

    private final PromoteStudentsUseCase promotion;

    PromotionController(PromoteStudentsUseCase promotion) {
        this.promotion = promotion;
    }

    @PostMapping("/preview")
    @PreAuthorize("hasAuthority('STUDENT_PROMOTE')")
    @Operation(summary = "Preview year-end promotion: suggested decision and class per student")
    ApiResponse<PromotionPreviewResponse> preview(@Valid @RequestBody PromotionRequest request) {
        return ApiResponse.of(promotion.preview(request));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('STUDENT_PROMOTE')")
    @Operation(summary = "Run year-end promotion with the given decisions (others get the default)")
    ApiResponse<PromotionResultResponse> confirm(@Valid @RequestBody PromotionRequest request) {
        return ApiResponse.of(promotion.confirm(request));
    }
}
