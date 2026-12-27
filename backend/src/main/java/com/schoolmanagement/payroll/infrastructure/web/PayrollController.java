package com.schoolmanagement.payroll.infrastructure.web;

import com.schoolmanagement.payroll.application.dto.request.PayrollRequests;
import com.schoolmanagement.payroll.application.dto.response.PayrollResponses;
import com.schoolmanagement.payroll.application.usecase.EmployeeSalaryUseCase;
import com.schoolmanagement.payroll.application.usecase.PayrollDocumentsUseCase;
import com.schoolmanagement.payroll.application.usecase.PayrollRunUseCase;
import com.schoolmanagement.payroll.application.usecase.PayrollSetupUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Payroll: set-up (PAYROLL_MANAGE), salaries, periods and runs. Approving and paying need PAYROLL_APPROVE and a
 * different person from the one who calculated the payroll.
 */
@RestController
@RequestMapping("/api/v1/payroll")
@Tag(name = "Payroll")
class PayrollController {

    private final PayrollSetupUseCase setup;
    private final EmployeeSalaryUseCase salaries;
    private final PayrollRunUseCase runs;
    private final PayrollDocumentsUseCase documents;

    PayrollController(PayrollSetupUseCase setup, EmployeeSalaryUseCase salaries, PayrollRunUseCase runs,
                      PayrollDocumentsUseCase documents) {
        this.setup = setup;
        this.salaries = salaries;
        this.runs = runs;
        this.documents = documents;
    }

    // ---- set-up

    @PostMapping("/defaults")
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    @Operation(summary = "Create the default components (PAYE table, NSSF, WCF, SDL, HESLB …) and the Standard structure where missing")
    ApiResponse<List<PayrollResponses.Component>> defaults() {
        return ApiResponse.of(setup.applyDefaults());
    }

    @GetMapping("/components")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ApiResponse<List<PayrollResponses.Component>> components() {
        return ApiResponse.of(setup.components());
    }

    @PostMapping("/components")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    ApiResponse<PayrollResponses.Component> createComponent(@Valid @RequestBody PayrollRequests.ComponentRequest request) {
        return ApiResponse.of(setup.createComponent(request));
    }

    @PutMapping("/components/{id}")
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    @Operation(summary = "Change a component and replace its effective-dated rates (a new statutory rate = a new dated row)")
    ApiResponse<PayrollResponses.Component> updateComponent(@PathVariable UUID id, @Valid @RequestBody PayrollRequests.ComponentRequest request) {
        return ApiResponse.of(setup.updateComponent(id, request));
    }

    @GetMapping("/structures")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ApiResponse<List<PayrollResponses.Structure>> structures() {
        return ApiResponse.of(setup.structures());
    }

    @PostMapping("/structures")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    ApiResponse<PayrollResponses.Structure> createStructure(@Valid @RequestBody PayrollRequests.StructureRequest request) {
        return ApiResponse.of(setup.createStructure(request));
    }

    @PutMapping("/structures/{id}")
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    ApiResponse<PayrollResponses.Structure> updateStructure(@PathVariable UUID id, @Valid @RequestBody PayrollRequests.StructureRequest request) {
        return ApiResponse.of(setup.updateStructure(id, request));
    }

    // ---- salaries

    @GetMapping("/employees")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ApiResponse<List<PayrollResponses.EmployeeSalary>> employees() {
        return ApiResponse.of(salaries.list());
    }

    @GetMapping("/employees/{employeeId}")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ApiResponse<PayrollResponses.EmployeePayroll> employee(@PathVariable UUID employeeId) {
        return ApiResponse.of(salaries.get(employeeId));
    }

    @PostMapping("/employees/{employeeId}/assignments")
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    @Operation(summary = "Set the basic salary and structure from a date (the current one ends the day before)")
    ApiResponse<PayrollResponses.EmployeePayroll> assign(@PathVariable UUID employeeId,
                                                         @Valid @RequestBody PayrollRequests.AssignmentRequest request) {
        return ApiResponse.of(salaries.assign(employeeId, request));
    }

    @PostMapping("/employees/{employeeId}/components")
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    @Operation(summary = "Add a component for this employee only (HESLB, loan, allowance) or their own amount")
    ApiResponse<PayrollResponses.EmployeePayroll> addComponent(@PathVariable UUID employeeId,
                                                               @Valid @RequestBody PayrollRequests.EmployeeComponentRequest request) {
        return ApiResponse.of(salaries.addComponent(employeeId, request));
    }

    @PostMapping("/employees/{employeeId}/components/{id}/end")
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    ApiResponse<PayrollResponses.EmployeePayroll> endComponent(@PathVariable UUID employeeId, @PathVariable UUID id,
                                                               @Valid @RequestBody PayrollRequests.EndRequest request) {
        return ApiResponse.of(salaries.endComponent(employeeId, id, request.endDate()));
    }

    @GetMapping("/employees/{employeeId}/payslips")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ApiResponse<List<PayrollResponses.Record>> employeePayslips(@PathVariable UUID employeeId) {
        return ApiResponse.of(runs.paidOfEmployee(employeeId));
    }

    // ---- periods and runs

    @GetMapping("/periods")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ApiResponse<List<PayrollResponses.Period>> periods() {
        return ApiResponse.of(runs.periods());
    }

    @PostMapping("/periods")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    @Operation(summary = "Open a pay month (working days default to Monday–Friday)")
    ApiResponse<PayrollResponses.Period> createPeriod(@Valid @RequestBody PayrollRequests.PeriodRequest request) {
        return ApiResponse.of(runs.createPeriod(request));
    }

    @PutMapping("/periods/{id}/working-days")
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    ApiResponse<PayrollResponses.Period> workingDays(@PathVariable UUID id, @Valid @RequestBody PayrollRequests.WorkingDaysRequest request) {
        return ApiResponse.of(runs.setWorkingDays(id, request.workingDays()));
    }

    @PostMapping("/periods/{id}/runs")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    ApiResponse<PayrollResponses.RunSummary> createRun(@PathVariable UUID id) {
        return ApiResponse.of(runs.createRun(id));
    }

    @GetMapping("/runs/{id}")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ApiResponse<PayrollResponses.RunSummary> run(@PathVariable UUID id) {
        return ApiResponse.of(runs.get(id));
    }

    @PostMapping("/runs/{id}/calculate")
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    @Operation(summary = "Calculate (or recalculate) every employee's pay; returns warnings")
    ApiResponse<PayrollResponses.Calculation> calculate(@PathVariable UUID id) {
        return ApiResponse.of(runs.calculate(id));
    }

    @PostMapping("/runs/{id}/approve")
    @PreAuthorize("hasAuthority('PAYROLL_APPROVE')")
    @Operation(summary = "Approve a calculated payroll (not by the person who calculated it)")
    ApiResponse<PayrollResponses.RunSummary> approve(@PathVariable UUID id) {
        return ApiResponse.of(runs.approve(id));
    }

    @PostMapping("/runs/{id}/reopen")
    @PreAuthorize("hasAuthority('PAYROLL_APPROVE')")
    @Operation(summary = "Send an approved, unpaid payroll back for recalculation")
    ApiResponse<PayrollResponses.RunSummary> reopen(@PathVariable UUID id) {
        return ApiResponse.of(runs.reopen(id));
    }

    @PostMapping("/runs/{id}/pay")
    @PreAuthorize("hasAuthority('PAYROLL_APPROVE')")
    @Operation(summary = "Record the payment: closes the month, notifies employees, publishes PayrollPaidEvent")
    ApiResponse<PayrollResponses.RunSummary> pay(@PathVariable UUID id, @Valid @RequestBody PayrollRequests.PayRequest request) {
        return ApiResponse.of(runs.pay(id, request));
    }

    @PostMapping("/runs/{id}/cancel")
    @PreAuthorize("hasAuthority('PAYROLL_MANAGE')")
    ApiResponse<PayrollResponses.RunSummary> cancel(@PathVariable UUID id, @Valid @RequestBody(required = false) PayrollRequests.CancelRequest request) {
        return ApiResponse.of(runs.cancel(id, request == null ? null : request.reason()));
    }

    @GetMapping("/runs/{id}/records")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ApiResponse<List<PayrollResponses.Record>> records(@PathVariable UUID id) {
        return ApiResponse.of(runs.records(id));
    }

    @GetMapping("/records/{recordId}")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ApiResponse<PayrollResponses.Record> record(@PathVariable UUID recordId) {
        return ApiResponse.of(runs.record(recordId));
    }

    @GetMapping("/records/{recordId}/payslip")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ResponseEntity<byte[]> payslip(@PathVariable UUID recordId) {
        return file(documents.payslip(recordId), true);
    }

    @GetMapping("/runs/{id}/payslips")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    @Operation(summary = "Every payslip of the run in one PDF")
    ResponseEntity<byte[]> payslips(@PathVariable UUID id) {
        return file(documents.payslips(id), true);
    }

    @GetMapping("/runs/{id}/bank-file")
    @PreAuthorize("hasAuthority('PAYROLL_APPROVE') or hasAuthority('PAYROLL_MANAGE')")
    @Operation(summary = "Bank payment file (CSV) of an approved or paid payroll")
    ResponseEntity<byte[]> bankFile(@PathVariable UUID id) {
        return file(documents.bankFile(id), false);
    }

    @GetMapping("/runs/{id}/statutory")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    @Operation(summary = "PAYE, NSSF, WCF, SDL and HESLB totals with each employee's amounts")
    ApiResponse<PayrollResponses.Statutory> statutory(@PathVariable UUID id) {
        return ApiResponse.of(documents.statutory(id));
    }

    @GetMapping("/runs/{id}/statutory.csv")
    @PreAuthorize("hasAuthority('PAYROLL_VIEW')")
    ResponseEntity<byte[]> statutoryCsv(@PathVariable UUID id) {
        return file(documents.statutoryCsv(id), false);
    }

    private static ResponseEntity<byte[]> file(PayrollDocumentsUseCase.Document document, boolean inline) {
        ContentDisposition.Builder disposition = inline ? ContentDisposition.inline() : ContentDisposition.attachment();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.filename(document.filename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(document.content());
    }
}
