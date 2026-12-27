package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.accounting.application.dto.request.AccountingRequests;
import com.schoolmanagement.accounting.application.dto.response.AccountingResponses;
import com.schoolmanagement.accounting.domain.model.Account;
import com.schoolmanagement.accounting.domain.model.JournalEntry;
import com.schoolmanagement.accounting.domain.model.JournalStatus;
import com.schoolmanagement.accounting.domain.repository.AccountRepository;
import com.schoolmanagement.accounting.domain.repository.FinancialPeriodRepository;
import com.schoolmanagement.accounting.domain.repository.JournalEntryRepository;
import com.schoolmanagement.accounting.domain.service.PostingService;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Journal list and detail, manual journals and their reversal. Automatic journals are reversed only through their source. */
@Service
public class JournalsUseCase {

    private final JournalEntryRepository journals;
    private final AccountRepository accounts;
    private final FinancialPeriodRepository periods;
    private final PostingService posting;
    private final UserNames names;
    private final Clock clock;

    public JournalsUseCase(JournalEntryRepository journals, AccountRepository accounts, FinancialPeriodRepository periods,
                           PostingService posting, UserNames names, Clock clock) {
        this.journals = journals;
        this.accounts = accounts;
        this.periods = periods;
        this.posting = posting;
        this.names = names;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountingResponses.JournalSummary> search(LocalDate from, LocalDate to, String module, JournalStatus status,
                                                                   String text, Pageable pageable) {
        String like = text == null || text.isBlank() ? null : "%" + text.trim().toLowerCase() + "%";
        return PageResponse.from(journals.search(from == null ? LedgerReader.BEGINNING : from, to == null ? LedgerReader.END : to, blankToNull(module), status, like, pageable), JournalsUseCase::summary);
    }

    @Transactional(readOnly = true)
    public AccountingResponses.Journal get(UUID id) {
        JournalEntry j = journals.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Journal", id));
        Map<UUID, Account> byId = accounts.findAll().stream().collect(Collectors.toMap(Account::getId, Function.identity()));
        List<AccountingResponses.JournalLine> lines = j.getLines().stream().map(l -> {
            Account a = byId.get(l.getAccountId());
            return new AccountingResponses.JournalLine(l.getAccountId(), a == null ? "?" : a.getCode(), a == null ? "?" : a.getName(),
                    l.getDebit(), l.getCredit(), l.getDescription());
        }).toList();
        UUID reversedBy = j.getStatus() == JournalStatus.REVERSED
                ? journals.findByReversalOf(j.getId()).map(JournalEntry::getId).orElse(null)
                : null;
        String periodName = periods.findById(j.getPeriodId()).map(p -> p.getName()).orElse(null);
        return new AccountingResponses.Journal(j.getId(), j.getReferenceNumber(), j.getTransactionDate(), j.getDescription(),
                j.getSourceModule(), j.getSourceId(), j.getStatus().name(), periodName, j.getReversalOf(), reversedBy,
                j.getPostedAt(), names.lookup().of(j.getCreatedBy()), lines, j.totalDebit(), j.totalCredit());
    }

    @Transactional
    public AccountingResponses.Journal postManual(AccountingRequests.ManualJournalRequest request) {
        List<PostingService.Line> lines = request.lines().stream().map(l -> {
            boolean debit = l.debit() != null && l.debit().signum() > 0;
            boolean credit = l.credit() != null && l.credit().signum() > 0;
            if (debit == credit) {
                throw new BusinessRuleViolationException("JOURNAL_LINE", "Each line needs either a debit or a credit amount.");
            }
            return debit ? PostingService.Line.debit(l.accountId(), l.debit(), l.description())
                    : PostingService.Line.credit(l.accountId(), l.credit(), l.description());
        }).toList();
        JournalEntry journal = posting.post(new PostingService.Posting(request.date(), request.description(), PostingService.MANUAL,
                null, lines, CurrentUser.userId(), false));
        return get(journal.getId());
    }

    /** Reverses a manual journal. Automatic journals are reversed by reversing their source document (payment …). */
    @Transactional
    public AccountingResponses.Journal reverse(UUID id, AccountingRequests.ReverseRequest request) {
        JournalEntry journal = journals.findById(id).orElseThrow(() -> new ResourceNotFoundException("Journal", id));
        if (!PostingService.MANUAL.equals(journal.getSourceModule())) {
            throw new BusinessRuleViolationException("AUTOMATIC_JOURNAL",
                    "This journal was posted automatically: reverse its source document instead.");
        }
        JournalEntry reversal = posting.reverse(id, request.date() == null ? LocalDate.now(clock) : request.date(),
                "Reversal of " + journal.getReferenceNumber() + ": " + request.reason().trim(), PostingService.REVERSAL, id,
                CurrentUser.userId(), false);
        return get(reversal.getId());
    }

    static AccountingResponses.JournalSummary summary(JournalEntry j) {
        BigDecimal amount = j.totalDebit();
        return new AccountingResponses.JournalSummary(j.getId(), j.getReferenceNumber(), j.getTransactionDate(), j.getDescription(),
                j.getSourceModule(), j.getSourceId(), j.getStatus().name(), amount, j.getReversalOf(), j.getPostedAt());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
