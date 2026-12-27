package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.accounting.application.dto.request.AccountingRequests;
import com.schoolmanagement.accounting.application.dto.response.AccountingResponses;
import com.schoolmanagement.accounting.domain.model.ExpenseCategory;
import com.schoolmanagement.accounting.domain.model.ExpensePayment;
import com.schoolmanagement.accounting.domain.model.ExpenseRecord;
import com.schoolmanagement.accounting.domain.model.ExpenseRequest;
import com.schoolmanagement.accounting.domain.model.ExpenseRequestStatus;
import com.schoolmanagement.accounting.domain.model.JournalEntry;
import com.schoolmanagement.accounting.domain.repository.ExpenseCategoryRepository;
import com.schoolmanagement.accounting.domain.repository.ExpensePaymentRepository;
import com.schoolmanagement.accounting.domain.repository.ExpenseRecordRepository;
import com.schoolmanagement.accounting.domain.repository.ExpenseRequestRepository;
import com.schoolmanagement.accounting.domain.repository.JournalEntryRepository;
import com.schoolmanagement.accounting.domain.service.ChartTemplate;
import com.schoolmanagement.accounting.domain.service.PostingService;
import com.schoolmanagement.accounting.events.ExpensePaidEvent;
import com.schoolmanagement.audit.ApprovalApi;
import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Expense flow: request (anyone with ACCOUNTING_EXPENSE_REQUEST) → EXPENSE_APPROVAL workflow (a different person) →
 * expense record (the bill, at most the approved amount) → one or more payments, each posted at once
 * (Dr the category's expense account, Cr cash/bank/mobile) and announced with {@link ExpensePaidEvent}.
 */
@Service
public class ExpensesUseCase {

    public static final String ENTITY = "ExpenseRequest";

    private final ExpenseRequestRepository requests;
    private final ExpenseRecordRepository records;
    private final ExpensePaymentRepository payments;
    private final ExpenseCategoryRepository categories;
    private final JournalEntryRepository journals;
    private final PostingService posting;
    private final ApprovalApi approvals;
    private final AuditApi audit;
    private final UserNames names;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ExpensesUseCase(ExpenseRequestRepository requests, ExpenseRecordRepository records, ExpensePaymentRepository payments,
                           ExpenseCategoryRepository categories, JournalEntryRepository journals, PostingService posting,
                           ApprovalApi approvals, AuditApi audit, UserNames names, ApplicationEventPublisher events, Clock clock) {
        this.requests = requests;
        this.records = records;
        this.payments = payments;
        this.categories = categories;
        this.journals = journals;
        this.posting = posting;
        this.approvals = approvals;
        this.audit = audit;
        this.names = names;
        this.events = events;
        this.clock = clock;
    }

    // ---- requests

    @Transactional
    public AccountingResponses.ExpenseRequest request(AccountingRequests.ExpenseRequestBody body) {
        if (body.categoryId() != null) {
            requireCategory(body.categoryId());
        }
        UUID by = CurrentUser.userId();
        ExpenseRequest request = requests.saveAndFlush(new ExpenseRequest(by, body.amount(), body.purpose(), body.categoryId(),
                body.neededBy(), OffsetDateTime.now(clock)));
        approvals.submit(ApprovalApi.EXPENSE_APPROVAL, ENTITY, request.getId(), "Expense: " + request.getPurpose(),
                request.getAmount(), by);
        return toResponse(request, categoryMap(), names.lookup());
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountingResponses.ExpenseRequest> requests(ExpenseRequestStatus status, boolean mine, Pageable pageable) {
        Map<UUID, ExpenseCategory> byId = categoryMap();
        UserNames.Lookup lookup = names.lookup();
        return PageResponse.from(requests.search(status, mine ? CurrentUser.userId() : null, pageable), r -> toResponse(r, byId, lookup));
    }

    /** Approves the current workflow step; the request is approved when the last step approves (listener). */
    @Transactional
    public AccountingResponses.ExpenseRequest approve(UUID id, String note) {
        requirePending(id);
        approvals.decide(ApprovalApi.EXPENSE_APPROVAL, ENTITY, id, true, note);
        return get(id);
    }

    @Transactional
    public AccountingResponses.ExpenseRequest reject(UUID id, String note) {
        requirePending(id);
        approvals.decide(ApprovalApi.EXPENSE_APPROVAL, ENTITY, id, false, note == null || note.isBlank() ? "Rejected" : note);
        return get(id);
    }

    @Transactional
    public AccountingResponses.ExpenseRequest cancel(UUID id) {
        ExpenseRequest request = requests.lock(id).orElseThrow(() -> new ResourceNotFoundException("Expense request", id));
        request.cancel(CurrentUser.userId(), OffsetDateTime.now(clock));
        approvals.cancel(ApprovalApi.EXPENSE_APPROVAL, ENTITY, id);
        return get(id);
    }

    /** Called by the approval listener in the deciding transaction. */
    @Transactional
    public void completeDecision(UUID id, boolean approved, UUID by, String note) {
        ExpenseRequest request = requests.lock(id).orElseThrow(() -> new ResourceNotFoundException("Expense request", id));
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (approved) {
            request.approve(by, note, now);
        } else {
            request.reject(by, note, now);
        }
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), by, approved ? AuditAction.APPROVE : AuditAction.REJECT,
                "accounting", ENTITY, id).withDetails(Map.of("amount", request.getAmount().toPlainString(),
                "purpose", request.getPurpose(), "note", note == null ? "" : note)));
    }

    @Transactional(readOnly = true)
    public AccountingResponses.ExpenseRequest get(UUID id) {
        ExpenseRequest request = requests.findById(id).orElseThrow(() -> new ResourceNotFoundException("Expense request", id));
        return toResponse(request, categoryMap(), names.lookup());
    }

    private void requirePending(UUID id) {
        ExpenseRequest request = requests.findById(id).orElseThrow(() -> new ResourceNotFoundException("Expense request", id));
        if (!request.pending()) {
            throw new BusinessRuleViolationException("EXPENSE_DECIDED", "This expense request has already been decided.");
        }
    }

    // ---- expense records and payments

    @Transactional
    public AccountingResponses.Expense record(AccountingRequests.ExpenseRecordRequest body) {
        ExpenseRequest request = requests.lock(body.requestId())
                .orElseThrow(() -> new ResourceNotFoundException("Expense request", body.requestId()));
        if (records.existsByRequestId(request.getId())) {
            throw new BusinessRuleViolationException("EXPENSE_RECORDED", "This expense request has already been recorded.");
        }
        requireCategory(body.categoryId());
        ExpenseRecord expense = records.saveAndFlush(new ExpenseRecord(request, body.categoryId(), body.amount(), body.date(),
                body.description() == null || body.description().isBlank() ? request.getPurpose() : body.description(),
                body.supplier(), CurrentUser.userId(), OffsetDateTime.now(clock)));
        return expense(expense.getId());
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountingResponses.Expense> expenses(LocalDate from, LocalDate to, UUID categoryId, Pageable pageable) {
        Map<UUID, ExpenseCategory> byId = categoryMap();
        UserNames.Lookup lookup = names.lookup();
        var page = records.search(from == null ? LedgerReader.BEGINNING : from, to == null ? LedgerReader.END : to, categoryId, pageable);
        Map<UUID, List<ExpensePayment>> paid = payments.findByExpenses(page.getContent().stream().map(ExpenseRecord::getId).toList())
                .stream().collect(Collectors.groupingBy(ExpensePayment::getExpenseId));
        return PageResponse.from(page, e -> toResponse(e, paid.getOrDefault(e.getId(), List.of()), byId, lookup, false));
    }

    @Transactional(readOnly = true)
    public AccountingResponses.Expense expense(UUID id) {
        ExpenseRecord expense = records.findById(id).orElseThrow(() -> new ResourceNotFoundException("Expense", id));
        return toResponse(expense, payments.findByExpense(id), categoryMap(), names.lookup(), true);
    }

    /** Pays (part of) an expense: the expense row is locked so payments never exceed it; posts the journal at once. */
    @Transactional
    public AccountingResponses.Expense pay(UUID expenseId, AccountingRequests.ExpensePaymentRequest body) {
        ExpenseRecord expense = records.lock(expenseId).orElseThrow(() -> new ResourceNotFoundException("Expense", expenseId));
        BigDecimal balance = expense.getAmount().subtract(payments.totalPaid(expenseId));
        if (body.amount().compareTo(balance) > 0) {
            throw new BusinessRuleViolationException("EXPENSE_OVERPAID",
                    "The payment is more than the unpaid balance (" + balance.setScale(2).toPlainString() + ").");
        }
        UUID by = CurrentUser.userId();
        ExpensePayment payment = payments.saveAndFlush(new ExpensePayment(expenseId, body.amount(), body.date(), body.reference(),
                body.paidFrom(), by, OffsetDateTime.now(clock)));
        ExpenseCategory category = requireCategory(expense.getCategoryId());
        String text = category.getName() + (expense.getSupplier() == null ? "" : " — " + expense.getSupplier());
        List<PostingService.Line> lines = List.of(
                category.getAccountId() != null ? PostingService.Line.debit(category.getAccountId(), body.amount(), text)
                        : PostingService.Line.debit(ChartTemplate.OTHER_EXPENSES, body.amount(), text),
                PostingService.Line.credit(ChartTemplate.cashAccountCode(body.paidFrom()), body.amount(), text));
        JournalEntry journal = posting.post(new PostingService.Posting(body.date(), "Expense paid — " + text
                + (expense.getDescription() == null ? "" : ": " + expense.getDescription()),
                PostingService.EXPENSE_PAYMENT, payment.getId(), lines, by, false));
        payment.posted(journal.getId());
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), by, AuditAction.CREATE, "accounting", "ExpensePayment",
                payment.getId()).withDetails(Map.of("expenseId", expenseId.toString(), "amount", body.amount().toPlainString(),
                "journal", journal.getReferenceNumber())));
        events.publishEvent(new ExpensePaidEvent(TenantContext.requireSchoolId(), expenseId, payment.getId(), body.amount(),
                body.date(), journal.getId(), clock.instant()));
        return expense(expenseId);
    }

    // ---- mapping

    private ExpenseCategory requireCategory(UUID id) {
        return categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Expense category", id));
    }

    private Map<UUID, ExpenseCategory> categoryMap() {
        return categories.findAll().stream().collect(Collectors.toMap(ExpenseCategory::getId, Function.identity()));
    }

    private AccountingResponses.ExpenseRequest toResponse(ExpenseRequest r, Map<UUID, ExpenseCategory> categories, UserNames.Lookup lookup) {
        String waiting = r.pending() ? approvals.status(ApprovalApi.EXPENSE_APPROVAL, ENTITY, r.getId())
                .filter(ApprovalApi.Status::pending).map(ApprovalApi.Status::waitingForRole).orElse(null) : null;
        ExpenseCategory c = r.getCategoryId() == null ? null : categories.get(r.getCategoryId());
        return new AccountingResponses.ExpenseRequest(r.getId(), r.getAmount(), r.getPurpose(), r.getCategoryId(),
                c == null ? null : c.getName(), r.getNeededBy(), r.getStatus().name(), r.getRequestedBy(), lookup.of(r.getRequestedBy()),
                r.getCreatedAt(), lookup.of(r.getDecidedBy()), r.getDecidedAt(), r.getDecisionNote(), waiting,
                r.getStatus() == ExpenseRequestStatus.APPROVED && records.existsByRequestId(r.getId()));
    }

    private AccountingResponses.Expense toResponse(ExpenseRecord e, List<ExpensePayment> list, Map<UUID, ExpenseCategory> categories,
                                                   UserNames.Lookup lookup, boolean withPayments) {
        BigDecimal paid = list.stream().map(ExpensePayment::getAmount).reduce(Money.ZERO, BigDecimal::add);
        BigDecimal balance = e.getAmount().subtract(paid);
        String status = paid.signum() == 0 ? "UNPAID" : balance.signum() > 0 ? "PARTIALLY_PAID" : "PAID";
        ExpenseCategory c = categories.get(e.getCategoryId());
        List<AccountingResponses.ExpensePayment> paymentRows = withPayments ? list.stream().map(p ->
                new AccountingResponses.ExpensePayment(p.getId(), p.getAmount(), p.getDate(), p.getPaidFrom().name(), p.getReference(),
                        p.getJournalId(), p.getJournalId() == null ? null
                        : journals.findById(p.getJournalId()).map(JournalEntry::getReferenceNumber).orElse(null))).toList() : List.of();
        return new AccountingResponses.Expense(e.getId(), e.getRequestId(), e.getCategoryId(), c == null ? null : c.getName(),
                e.getAmount(), paid, balance, status, e.getDate(), e.getSupplier(), e.getDescription(), lookup.of(e.getCreatedBy()),
                paymentRows);
    }
}
