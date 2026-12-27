package com.schoolmanagement.finance.infrastructure.web;

import com.schoolmanagement.finance.application.dto.request.AwardScholarshipRequest;
import com.schoolmanagement.finance.application.dto.request.DiscountRequest;
import com.schoolmanagement.finance.application.dto.request.OptionalFeeRequest;
import com.schoolmanagement.finance.application.dto.response.StatementResponse;
import com.schoolmanagement.finance.application.dto.response.StudentFeeProfileResponse;
import com.schoolmanagement.finance.application.usecase.ManageStudentFeesUseCase;
import com.schoolmanagement.finance.application.usecase.StatementUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/** A student's fee account, statement, optional services, discounts and scholarships. */
@RestController
@RequestMapping("/api/v1/finance/students/{studentId}")
@Tag(name = "Finance – student fees")
class StudentFeesController {

    private final ManageStudentFeesUseCase fees;
    private final StatementUseCase statements;

    StudentFeesController(ManageStudentFeesUseCase fees, StatementUseCase statements) {
        this.fees = fees;
        this.statements = statements;
    }

    @GetMapping("/fees")
    @PreAuthorize("hasAuthority('FINANCE_VIEW')")
    ApiResponse<StudentFeeProfileResponse> profile(@PathVariable UUID studentId) {
        return ApiResponse.of(fees.profile(studentId));
    }

    @GetMapping("/statement")
    @PreAuthorize("hasAuthority('FINANCE_VIEW')")
    ApiResponse<StatementResponse> statement(@PathVariable UUID studentId) {
        return ApiResponse.of(statements.statement(studentId));
    }

    @PostMapping("/optional-fees")
    @PreAuthorize("hasAuthority('FINANCE_INVOICE_MANAGE')")
    ApiResponse<StudentFeeProfileResponse> subscribe(@PathVariable UUID studentId, @Valid @RequestBody OptionalFeeRequest request) {
        return ApiResponse.of(fees.subscribe(studentId, request));
    }

    @DeleteMapping("/optional-fees/{id}")
    @PreAuthorize("hasAuthority('FINANCE_INVOICE_MANAGE')")
    ApiResponse<StudentFeeProfileResponse> unsubscribe(@PathVariable UUID studentId, @PathVariable UUID id) {
        return ApiResponse.of(fees.unsubscribe(studentId, id));
    }

    @PostMapping("/discounts")
    @PreAuthorize("hasAuthority('FINANCE_DISCOUNT_MANAGE')")
    ApiResponse<StudentFeeProfileResponse> addDiscount(@PathVariable UUID studentId, @Valid @RequestBody DiscountRequest request) {
        return ApiResponse.of(fees.addDiscount(studentId, request));
    }

    @DeleteMapping("/discounts/{id}")
    @PreAuthorize("hasAuthority('FINANCE_DISCOUNT_MANAGE')")
    ApiResponse<StudentFeeProfileResponse> removeDiscount(@PathVariable UUID studentId, @PathVariable UUID id) {
        return ApiResponse.of(fees.removeDiscount(studentId, id));
    }

    @PostMapping("/scholarships")
    @PreAuthorize("hasAuthority('FINANCE_DISCOUNT_MANAGE')")
    ApiResponse<StudentFeeProfileResponse> award(@PathVariable UUID studentId, @Valid @RequestBody AwardScholarshipRequest request) {
        return ApiResponse.of(fees.award(studentId, request));
    }

    @PutMapping("/scholarships/{id}/end")
    @PreAuthorize("hasAuthority('FINANCE_DISCOUNT_MANAGE')")
    ApiResponse<StudentFeeProfileResponse> endAward(@PathVariable UUID studentId, @PathVariable UUID id,
                                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.of(fees.endAward(studentId, id, date));
    }
}
