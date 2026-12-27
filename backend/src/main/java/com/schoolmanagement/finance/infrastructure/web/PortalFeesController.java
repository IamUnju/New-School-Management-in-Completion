package com.schoolmanagement.finance.infrastructure.web;

import com.schoolmanagement.finance.application.dto.request.PortalPaymentRequest;
import com.schoolmanagement.finance.application.dto.response.MobilePaymentResponse;
import com.schoolmanagement.finance.application.dto.response.PortalFeesResponse;
import com.schoolmanagement.finance.application.usecase.PaymentQueriesUseCase;
import com.schoolmanagement.finance.application.usecase.PortalFeesUseCase;
import com.schoolmanagement.shared.security.authorization.PortalAccess;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Parent and student portal: balance, invoices, receipts, and "pay now" by mobile money (parents only). */
@RestController
@RequestMapping("/api/v1/portal/students/{studentId}")
@Tag(name = "Portal – fees")
class PortalFeesController {

    private final PortalFeesUseCase fees;

    PortalFeesController(PortalFeesUseCase fees) {
        this.fees = fees;
    }

    @GetMapping("/fees")
    @PortalAccess.ParentOrSelf
    @Operation(summary = "Statement (balance, credit, invoices, payments) and the mobile money networks for pay now")
    ApiResponse<PortalFeesResponse> fees(@PathVariable UUID studentId) {
        return ApiResponse.of(fees.fees(studentId));
    }

    @GetMapping("/payments/{paymentId}/receipt")
    @PortalAccess.ParentOrSelf
    ResponseEntity<byte[]> receipt(@PathVariable UUID studentId, @PathVariable UUID paymentId) {
        PaymentQueriesUseCase.ReceiptFile file = fees.receipt(studentId, paymentId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.fileName()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(file.content());
    }

    @PostMapping("/payments/mobile")
    @PortalAccess.Parent
    @Operation(summary = "Pay now: send a USSD push to the parent's phone for the child's control number")
    ApiResponse<MobilePaymentResponse> payNow(@PathVariable UUID studentId, @Valid @RequestBody PortalPaymentRequest request) {
        return ApiResponse.of(fees.payNow(studentId, request));
    }
}
