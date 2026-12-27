package com.schoolmanagement.finance.infrastructure.web;

import com.schoolmanagement.finance.application.dto.request.GenerateInvoicesRequest;
import com.schoolmanagement.finance.application.dto.request.ReasonRequest;
import com.schoolmanagement.finance.application.dto.response.DebtorsResponse;
import com.schoolmanagement.finance.application.dto.response.InvoiceGenerationResponse;
import com.schoolmanagement.finance.application.dto.response.InvoiceResponse;
import com.schoolmanagement.finance.application.usecase.DebtorsUseCase;
import com.schoolmanagement.finance.application.usecase.GenerateInvoicesUseCase;
import com.schoolmanagement.finance.application.usecase.InvoiceQueriesUseCase;
import com.schoolmanagement.finance.domain.model.InvoiceStatus;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.UUID;

/** Invoices and the debtors list. */
@RestController
@RequestMapping("/api/v1/finance")
@Tag(name = "Finance – invoices")
class InvoiceController {

    private final InvoiceQueriesUseCase invoices;
    private final GenerateInvoicesUseCase generator;
    private final DebtorsUseCase debtors;

    InvoiceController(InvoiceQueriesUseCase invoices, GenerateInvoicesUseCase generator, DebtorsUseCase debtors) {
        this.invoices = invoices;
        this.generator = generator;
        this.debtors = debtors;
    }

    @GetMapping("/invoices")
    @PreAuthorize("hasAuthority('FINANCE_VIEW')")
    PageResponse<InvoiceResponse> search(@RequestParam(required = false) UUID academicYearId,
                                         @RequestParam(required = false) UUID termId,
                                         @RequestParam(required = false) InvoiceStatus status,
                                         @RequestParam(required = false) UUID studentId,
                                         @RequestParam(required = false) UUID classId,
                                         @RequestParam(required = false) String q, Pageable pageable) {
        return invoices.search(new InvoiceQueriesUseCase.Filter(academicYearId, termId, status, studentId, classId, q), pageable);
    }

    @GetMapping("/invoices/{id}")
    @PreAuthorize("hasAuthority('FINANCE_VIEW')")
    ApiResponse<InvoiceResponse> get(@PathVariable UUID id) {
        return ApiResponse.of(invoices.get(id));
    }

    @PostMapping("/invoices/generate")
    @PreAuthorize("hasAuthority('FINANCE_INVOICE_MANAGE')")
    @Operation(summary = "Issue term invoices from the ACTIVE fee structures (idempotent: invoiced students are skipped)")
    ApiResponse<InvoiceGenerationResponse> generate(@Valid @RequestBody GenerateInvoicesRequest request) {
        return ApiResponse.of(generator.generate(request));
    }

    @PostMapping("/invoices/{id}/cancel")
    @PreAuthorize("hasAuthority('FINANCE_INVOICE_MANAGE')")
    @Operation(summary = "Cancel an invoice that has no payment allocated (reason is audited)")
    ApiResponse<InvoiceResponse> cancel(@PathVariable UUID id, @Valid @RequestBody ReasonRequest request) {
        return ApiResponse.of(invoices.cancel(id, request.reason()));
    }

    @GetMapping("/debtors")
    @PreAuthorize("hasAuthority('FINANCE_VIEW')")
    @Operation(summary = "Students who owe fees, largest balance first, with ageing (not due, 1–30, 31–60, 61–90, 90+ days)")
    ApiResponse<DebtorsResponse> debtors(@RequestParam(required = false) UUID classId,
                                         @RequestParam(required = false) UUID gradeLevelId,
                                         @RequestParam(required = false) BigDecimal minBalance,
                                         @RequestParam(required = false) Integer minDaysOverdue,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.of(debtors.debtors(new DebtorsUseCase.Filter(classId, gradeLevelId, minBalance, minDaysOverdue), page, size));
    }
}
