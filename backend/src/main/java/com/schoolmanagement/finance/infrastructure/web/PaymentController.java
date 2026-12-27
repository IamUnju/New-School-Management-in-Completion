package com.schoolmanagement.finance.infrastructure.web;

import com.schoolmanagement.finance.application.dto.request.DecisionRequest;
import com.schoolmanagement.finance.application.dto.request.MobilePaymentRequest;
import com.schoolmanagement.finance.application.dto.request.ReasonRequest;
import com.schoolmanagement.finance.application.dto.request.RecordPaymentRequest;
import com.schoolmanagement.finance.application.dto.response.MobilePaymentResponse;
import com.schoolmanagement.finance.application.dto.response.PaymentMethodResponse;
import com.schoolmanagement.finance.application.dto.response.PaymentResponse;
import com.schoolmanagement.finance.application.dto.response.ReversalRequestResponse;
import com.schoolmanagement.finance.application.usecase.MobilePaymentUseCase;
import com.schoolmanagement.finance.application.usecase.PaymentQueriesUseCase;
import com.schoolmanagement.finance.application.usecase.PaymentReversalUseCase;
import com.schoolmanagement.finance.application.usecase.RecordPaymentUseCase;
import com.schoolmanagement.finance.domain.model.PaymentStatus;
import com.schoolmanagement.finance.domain.model.ReversalRequestStatus;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Payments, receipts, mobile-money requests and reversals. */
@RestController
@RequestMapping("/api/v1/finance")
@Tag(name = "Finance – payments")
class PaymentController {

    private final RecordPaymentUseCase record;
    private final PaymentQueriesUseCase queries;
    private final PaymentReversalUseCase reversals;
    private final MobilePaymentUseCase mobile;

    PaymentController(RecordPaymentUseCase record, PaymentQueriesUseCase queries, PaymentReversalUseCase reversals,
                      MobilePaymentUseCase mobile) {
        this.record = record;
        this.queries = queries;
        this.reversals = reversals;
        this.mobile = mobile;
    }

    @GetMapping("/payment-methods")
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_VIEW') or hasAuthority('FINANCE_VIEW')")
    ApiResponse<List<PaymentMethodResponse>> methods() {
        return ApiResponse.of(queries.methods());
    }

    @GetMapping("/payments/gateway")
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_VIEW')")
    ApiResponse<Map<String, String>> gateway() {
        return ApiResponse.of(Map.of("provider", mobile.activeProvider()));
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_VIEW')")
    PageResponse<PaymentResponse> search(@RequestParam(required = false) PaymentStatus status,
                                         @RequestParam(required = false) UUID methodId,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @RequestParam(required = false) UUID studentId,
                                         @RequestParam(required = false) String q, Pageable pageable) {
        return queries.search(new PaymentQueriesUseCase.Filter(status, methodId, from, to, studentId, q), pageable);
    }

    @GetMapping("/payments/{id}")
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_VIEW')")
    ApiResponse<PaymentResponse> get(@PathVariable UUID id) {
        return ApiResponse.of(queries.get(id));
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_CREATE')")
    @Operation(summary = "Record a payment (allocated to the oldest unpaid invoice first; a receipt is issued)")
    ApiResponse<PaymentResponse> create(@Valid @RequestBody RecordPaymentRequest request) {
        return ApiResponse.of(record.record(request));
    }

    @PostMapping("/payments/mobile")
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_CREATE')")
    @Operation(summary = "Send a mobile money (USSD push) request to the payer's phone")
    ApiResponse<MobilePaymentResponse> mobile(@Valid @RequestBody MobilePaymentRequest request) {
        return ApiResponse.of(mobile.requestPush(request));
    }

    @GetMapping("/payments/{id}/receipt")
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_VIEW')")
    ResponseEntity<byte[]> receipt(@PathVariable UUID id) {
        PaymentQueriesUseCase.ReceiptFile file = queries.receipt(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(file.fileName()).build().toString())
                .body(file.content());
    }

    @PostMapping("/payments/{id}/reversal-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_CREATE') or hasAuthority('FINANCE_PAYMENT_REVERSE')")
    @Operation(summary = "Ask for a payment to be reversed (another person with FINANCE_PAYMENT_REVERSE approves)")
    ApiResponse<ReversalRequestResponse> requestReversal(@PathVariable UUID id, @Valid @RequestBody ReasonRequest request) {
        return ApiResponse.of(reversals.request(id, request.reason()));
    }

    @GetMapping("/reversal-requests")
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_VIEW')")
    ApiResponse<List<ReversalRequestResponse>> reversalRequests(@RequestParam(required = false) ReversalRequestStatus status) {
        return ApiResponse.of(reversals.list(status));
    }

    @PostMapping("/reversal-requests/{id}/approve")
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_REVERSE')")
    ApiResponse<ReversalRequestResponse> approve(@PathVariable UUID id, @Valid @RequestBody(required = false) DecisionRequest request) {
        return ApiResponse.of(reversals.approve(id, request == null ? null : request.note()));
    }

    @PostMapping("/reversal-requests/{id}/reject")
    @PreAuthorize("hasAuthority('FINANCE_PAYMENT_REVERSE')")
    ApiResponse<ReversalRequestResponse> reject(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request) {
        return ApiResponse.of(reversals.reject(id, request.note()));
    }
}
