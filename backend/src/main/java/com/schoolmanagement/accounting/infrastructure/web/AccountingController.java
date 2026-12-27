package com.schoolmanagement.accounting.infrastructure.web;

import com.schoolmanagement.accounting.application.dto.request.AccountingRequests;
import com.schoolmanagement.accounting.application.dto.response.AccountingResponses;
import com.schoolmanagement.accounting.application.dto.response.FinancialReport;
import com.schoolmanagement.accounting.application.usecase.BudgetsUseCase;
import com.schoolmanagement.accounting.application.usecase.ExpensesUseCase;
import com.schoolmanagement.accounting.application.usecase.FinancialReportsUseCase;
import com.schoolmanagement.accounting.application.usecase.IncomeUseCase;
import com.schoolmanagement.accounting.application.usecase.JournalsUseCase;
import com.schoolmanagement.accounting.application.usecase.LedgerSetupUseCase;
import com.schoolmanagement.accounting.application.usecase.PeriodsUseCase;
import com.schoolmanagement.accounting.application.usecase.ReportExportUseCase;
import com.schoolmanagement.accounting.domain.model.ExpenseRequestStatus;
import com.schoolmanagement.accounting.domain.model.JournalStatus;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Double-entry accounting: chart of accounts, periods, journals, other income, expenses (request → approval → record →
 * payment), budgets and financial reports (JSON, PDF, Excel).
 */
@RestController
@RequestMapping("/api/v1/accounting")
@Tag(name = "Accounting")
class AccountingController {

    private static final String VIEW = "hasAuthority('ACCOUNTING_VIEW')";
    private static final String POST = "hasAuthority('ACCOUNTING_JOURNAL_POST')";

    private final LedgerSetupUseCase setup;
    private final PeriodsUseCase periods;
    private final JournalsUseCase journals;
    private final IncomeUseCase income;
    private final ExpensesUseCase expenses;
    private final BudgetsUseCase budgets;
    private final FinancialReportsUseCase reports;
    private final ReportExportUseCase export;

    AccountingController(LedgerSetupUseCase setup, PeriodsUseCase periods, JournalsUseCase journals, IncomeUseCase income,
                         ExpensesUseCase expenses, BudgetsUseCase budgets, FinancialReportsUseCase reports, ReportExportUseCase export) {
        this.setup = setup;
        this.periods = periods;
        this.journals = journals;
        this.income = income;
        this.expenses = expenses;
        this.budgets = budgets;
        this.reports = reports;
        this.export = export;
    }

    // ---- chart of accounts and categories

    @PostMapping("/setup")
    @PreAuthorize(POST)
    @Operation(summary = "Create the default chart of accounts and income/expense categories where missing")
    ApiResponse<AccountingResponses.SetupResult> applyDefaults() {
        return ApiResponse.of(setup.applyDefaults());
    }

    @GetMapping("/accounts")
    @PreAuthorize(VIEW)
    ApiResponse<List<AccountingResponses.Account>> accounts() {
        return ApiResponse.of(setup.accounts());
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(POST)
    ApiResponse<AccountingResponses.Account> createAccount(@Valid @RequestBody AccountingRequests.AccountRequest request) {
        return ApiResponse.of(setup.createAccount(request));
    }

    @PutMapping("/accounts/{id}")
    @PreAuthorize(POST)
    ApiResponse<AccountingResponses.Account> updateAccount(@PathVariable UUID id, @Valid @RequestBody AccountingRequests.AccountRequest request) {
        return ApiResponse.of(setup.updateAccount(id, request));
    }

    @GetMapping("/categories")
    @PreAuthorize(VIEW + " or hasAuthority('ACCOUNTING_EXPENSE_REQUEST')")
    ApiResponse<AccountingResponses.Categories> categories() {
        return ApiResponse.of(setup.categories());
    }

    @PostMapping("/categories/{kind}")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(POST)
    @Operation(summary = "Create an income or expense category (kind = income | expense)")
    ApiResponse<AccountingResponses.Category> createCategory(@PathVariable String kind,
                                                             @Valid @RequestBody AccountingRequests.CategoryRequest request) {
        return ApiResponse.of(setup.createCategory(isIncome(kind), request));
    }

    @PutMapping("/categories/{kind}/{id}")
    @PreAuthorize(POST)
    ApiResponse<AccountingResponses.Category> updateCategory(@PathVariable String kind, @PathVariable UUID id,
                                                             @Valid @RequestBody AccountingRequests.CategoryRequest request) {
        return ApiResponse.of(setup.updateCategory(isIncome(kind), id, request));
    }

    // ---- periods

    @GetMapping("/periods")
    @PreAuthorize(VIEW)
    ApiResponse<List<AccountingResponses.Period>> periods() {
        return ApiResponse.of(periods.list());
    }

    @PostMapping("/periods")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ACCOUNTING_PERIOD_CLOSE')")
    @Operation(summary = "Create a custom period (monthly periods are created automatically on first posting)")
    ApiResponse<AccountingResponses.Period> createPeriod(@Valid @RequestBody AccountingRequests.PeriodRequest request) {
        return ApiResponse.of(periods.create(request));
    }

    @PostMapping("/periods/{id}/close")
    @PreAuthorize("hasAuthority('ACCOUNTING_PERIOD_CLOSE')")
    @Operation(summary = "Close a period: no more postings are accepted into it")
    ApiResponse<AccountingResponses.Period> closePeriod(@PathVariable UUID id) {
        return ApiResponse.of(periods.close(id));
    }

    @PostMapping("/periods/{id}/reopen")
    @PreAuthorize("hasAuthority('ACCOUNTING_PERIOD_CLOSE')")
    ApiResponse<AccountingResponses.Period> reopenPeriod(@PathVariable UUID id) {
        return ApiResponse.of(periods.reopen(id));
    }

    // ---- journals

    @GetMapping("/journals")
    @PreAuthorize(VIEW)
    PageResponse<AccountingResponses.JournalSummary> journals(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String source, @RequestParam(required = false) JournalStatus status,
            @RequestParam(required = false) String q, Pageable pageable) {
        Pageable page = PageRequests.of(pageable, Set.of("transactionDate", "referenceNumber", "postedAt"),
                Sort.by(Sort.Order.desc("transactionDate"), Sort.Order.desc("referenceNumber")));
        return journals.search(from, to, source, status, q, page);
    }

    @GetMapping("/journals/{id}")
    @PreAuthorize(VIEW)
    ApiResponse<AccountingResponses.Journal> journal(@PathVariable UUID id) {
        return ApiResponse.of(journals.get(id));
    }

    @PostMapping("/journals")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(POST)
    @Operation(summary = "Post a manual journal (must balance; the period must be open)")
    ApiResponse<AccountingResponses.Journal> postJournal(@Valid @RequestBody AccountingRequests.ManualJournalRequest request) {
        return ApiResponse.of(journals.postManual(request));
    }

    @PostMapping("/journals/{id}/reverse")
    @PreAuthorize(POST)
    @Operation(summary = "Reverse a manual journal with a mirror journal")
    ApiResponse<AccountingResponses.Journal> reverseJournal(@PathVariable UUID id, @Valid @RequestBody AccountingRequests.ReverseRequest request) {
        return ApiResponse.of(journals.reverse(id, request));
    }

    // ---- other income

    @GetMapping("/income")
    @PreAuthorize(VIEW)
    PageResponse<AccountingResponses.Income> income(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID categoryId, Pageable pageable) {
        Pageable page = PageRequests.of(pageable, Set.of("date", "amount"), Sort.by(Sort.Order.desc("date"), Sort.Order.desc("createdAt")));
        return income.search(from, to, categoryId, page);
    }

    @PostMapping("/income")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(POST)
    @Operation(summary = "Record other income (posted at once: Dr cash/bank/mobile, Cr income account)")
    ApiResponse<AccountingResponses.Income> recordIncome(@Valid @RequestBody AccountingRequests.IncomeRequest request) {
        return ApiResponse.of(income.record(request));
    }

    // ---- expenses

    @PostMapping("/expense-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ACCOUNTING_EXPENSE_REQUEST')")
    @Operation(summary = "Request an expense; it goes to the EXPENSE_APPROVAL workflow")
    ApiResponse<AccountingResponses.ExpenseRequest> requestExpense(@Valid @RequestBody AccountingRequests.ExpenseRequestBody request) {
        return ApiResponse.of(expenses.request(request));
    }

    @GetMapping("/expense-requests")
    @PreAuthorize("hasAuthority('ACCOUNTING_EXPENSE_REQUEST') or hasAuthority('ACCOUNTING_EXPENSE_APPROVE') or " + VIEW)
    @Operation(summary = "Expense requests; mine=true shows only the signed-in user's requests")
    PageResponse<AccountingResponses.ExpenseRequest> expenseRequests(
            @RequestParam(required = false) ExpenseRequestStatus status, @RequestParam(defaultValue = "false") boolean mine,
            Pageable pageable) {
        Pageable page = PageRequests.of(pageable, Set.of("createdAt", "amount"), Sort.by(Sort.Order.desc("createdAt")));
        return expenses.requests(status, mine, page);
    }

    @PostMapping("/expense-requests/{id}/approve")
    @PreAuthorize("hasAuthority('ACCOUNTING_EXPENSE_APPROVE')")
    ApiResponse<AccountingResponses.ExpenseRequest> approveExpense(@PathVariable UUID id,
                                                                   @Valid @RequestBody(required = false) AccountingRequests.DecisionRequest request) {
        return ApiResponse.of(expenses.approve(id, request == null ? null : request.note()));
    }

    @PostMapping("/expense-requests/{id}/reject")
    @PreAuthorize("hasAuthority('ACCOUNTING_EXPENSE_APPROVE')")
    ApiResponse<AccountingResponses.ExpenseRequest> rejectExpense(@PathVariable UUID id,
                                                                  @Valid @RequestBody(required = false) AccountingRequests.DecisionRequest request) {
        return ApiResponse.of(expenses.reject(id, request == null ? null : request.note()));
    }

    @PostMapping("/expense-requests/{id}/cancel")
    @PreAuthorize("hasAuthority('ACCOUNTING_EXPENSE_REQUEST')")
    ApiResponse<AccountingResponses.ExpenseRequest> cancelExpense(@PathVariable UUID id) {
        return ApiResponse.of(expenses.cancel(id));
    }

    @GetMapping("/expenses")
    @PreAuthorize(VIEW + " or hasAuthority('ACCOUNTING_EXPENSE_APPROVE')")
    PageResponse<AccountingResponses.Expense> expenses(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID categoryId, Pageable pageable) {
        Pageable page = PageRequests.of(pageable, Set.of("date", "amount"), Sort.by(Sort.Order.desc("date"), Sort.Order.desc("createdAt")));
        return expenses.expenses(from, to, categoryId, page);
    }

    @PostMapping("/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ACCOUNTING_EXPENSE_APPROVE')")
    @Operation(summary = "Record the bill of an approved expense request")
    ApiResponse<AccountingResponses.Expense> recordExpense(@Valid @RequestBody AccountingRequests.ExpenseRecordRequest request) {
        return ApiResponse.of(expenses.record(request));
    }

    @GetMapping("/expenses/{id}")
    @PreAuthorize(VIEW + " or hasAuthority('ACCOUNTING_EXPENSE_APPROVE')")
    ApiResponse<AccountingResponses.Expense> expense(@PathVariable UUID id) {
        return ApiResponse.of(expenses.expense(id));
    }

    @PostMapping("/expenses/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ACCOUNTING_EXPENSE_APPROVE')")
    @Operation(summary = "Pay (part of) an expense: posted at once (Dr expense account, Cr cash/bank/mobile)")
    ApiResponse<AccountingResponses.Expense> payExpense(@PathVariable UUID id, @Valid @RequestBody AccountingRequests.ExpensePaymentRequest request) {
        return ApiResponse.of(expenses.pay(id, request));
    }

    // ---- budgets

    @GetMapping("/budgets")
    @PreAuthorize(VIEW + " or hasAuthority('ACCOUNTING_BUDGET_MANAGE')")
    ApiResponse<List<AccountingResponses.Budget>> budgets() {
        return ApiResponse.of(budgets.list());
    }

    @GetMapping("/budgets/{id}")
    @PreAuthorize(VIEW + " or hasAuthority('ACCOUNTING_BUDGET_MANAGE')")
    ApiResponse<AccountingResponses.Budget> budget(@PathVariable UUID id) {
        return ApiResponse.of(budgets.get(id));
    }

    @PostMapping("/budgets")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ACCOUNTING_BUDGET_MANAGE')")
    ApiResponse<AccountingResponses.Budget> createBudget(@Valid @RequestBody AccountingRequests.BudgetRequest request) {
        return ApiResponse.of(budgets.create(request));
    }

    @PutMapping("/budgets/{id}")
    @PreAuthorize("hasAuthority('ACCOUNTING_BUDGET_MANAGE')")
    ApiResponse<AccountingResponses.Budget> updateBudget(@PathVariable UUID id, @Valid @RequestBody AccountingRequests.BudgetUpdateRequest request) {
        return ApiResponse.of(budgets.update(id, request));
    }

    @PostMapping("/budgets/{id}/approve")
    @PreAuthorize("hasAuthority('ACCOUNTING_BUDGET_MANAGE')")
    ApiResponse<AccountingResponses.Budget> approveBudget(@PathVariable UUID id) {
        return ApiResponse.of(budgets.approve(id));
    }

    @PostMapping("/budgets/{id}/close")
    @PreAuthorize("hasAuthority('ACCOUNTING_BUDGET_MANAGE')")
    ApiResponse<AccountingResponses.Budget> closeBudget(@PathVariable UUID id) {
        return ApiResponse.of(budgets.close(id));
    }

    // ---- reports

    @GetMapping("/reports/{code}")
    @PreAuthorize(VIEW + " or hasAuthority('REPORTING_VIEW')")
    @Operation(summary = "INCOME_STATEMENT, BALANCE_SHEET, TRIAL_BALANCE, CASH_FLOW, EXPENSES, BUDGET_VS_ACTUAL (budgetId), REVENUE")
    ApiResponse<FinancialReport> report(@PathVariable String code,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                        @RequestParam(required = false) UUID budgetId) {
        return ApiResponse.of(reports.report(code, from, to, budgetId));
    }

    @GetMapping("/reports/{code}/export")
    @PreAuthorize(VIEW + " or hasAuthority('REPORTING_VIEW')")
    @Operation(summary = "Export a report as PDF (format=pdf) or Excel (format=xlsx)")
    ResponseEntity<byte[]> exportReport(@PathVariable String code,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                        @RequestParam(required = false) UUID budgetId,
                                        @RequestParam(defaultValue = "pdf") String format) {
        FinancialReport report = reports.report(code, from, to, budgetId);
        ReportExportUseCase.Document document = "xlsx".equalsIgnoreCase(format) || "excel".equalsIgnoreCase(format)
                ? export.excel(report) : export.pdf(report);
        boolean inline = document.contentType().equals("application/pdf");
        ContentDisposition.Builder disposition = inline ? ContentDisposition.inline() : ContentDisposition.attachment();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.filename(document.filename(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(document.content());
    }

    private static boolean isIncome(String kind) {
        return switch (kind.toLowerCase()) {
            case "income" -> true;
            case "expense" -> false;
            default -> throw new com.schoolmanagement.shared.domain.BusinessRuleViolationException("CATEGORY_KIND",
                    "Category kind must be income or expense.");
        };
    }
}
