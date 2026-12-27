package com.schoolmanagement.accounting.domain.service;

import com.schoolmanagement.accounting.domain.model.Account;
import com.schoolmanagement.accounting.domain.model.FinancialPeriod;
import com.schoolmanagement.accounting.domain.model.JournalEntry;
import com.schoolmanagement.accounting.domain.model.JournalLine;
import com.schoolmanagement.accounting.domain.repository.AccountRepository;
import com.schoolmanagement.accounting.domain.repository.FinancialPeriodRepository;
import com.schoolmanagement.accounting.domain.repository.JournalEntryRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.numbering.NumberSequenceService;
import com.schoolmanagement.shared.numbering.SequenceType;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The only way journals are written. Rules: a journal balances; it goes into the financial period containing its date,
 * which must be open (the period row is locked while posting, so closing a period and posting into it never
 * interleave); one live journal per source document (also a unique index); posted journals are only ever reversed.
 * <p>
 * Automatic postings (fee payments, payroll …) whose date falls in a closed period are posted on today's date instead,
 * so a late event never fails forever; manual postings into a closed period are rejected.
 */
@Service
public class PostingService {

    /** Source modules of automatic postings (journal_entries.source_module). */
    public static final String FEE_PAYMENT = "FEE_PAYMENT";
    public static final String FEE_REVERSAL = "FEE_REVERSAL";
    public static final String PAYROLL = "PAYROLL";
    public static final String EXPENSE_PAYMENT = "EXPENSE_PAYMENT";
    public static final String INCOME = "INCOME";
    public static final String MANUAL = "MANUAL";
    public static final String REVERSAL = "REVERSAL";

    public record Line(String accountCode, UUID accountId, BigDecimal debit, BigDecimal credit, String description) {

        public static Line debit(String accountCode, BigDecimal amount, String description) {
            return new Line(accountCode, null, amount, null, description);
        }

        public static Line credit(String accountCode, BigDecimal amount, String description) {
            return new Line(accountCode, null, null, amount, description);
        }

        public static Line debit(UUID accountId, BigDecimal amount, String description) {
            return new Line(null, accountId, amount, null, description);
        }

        public static Line credit(UUID accountId, BigDecimal amount, String description) {
            return new Line(null, accountId, null, amount, description);
        }
    }

    /**
     * @param automatic true for postings caused by another document (closed period → today's date)
     */
    public record Posting(LocalDate date, String description, String sourceModule, UUID sourceId, List<Line> lines,
                          UUID postedBy, boolean automatic) {
    }

    private final JournalEntryRepository journals;
    private final FinancialPeriodRepository periods;
    private final AccountRepository accounts;
    private final ChartOfAccountsSetup chart;
    private final NumberSequenceService numbers;
    private final Clock clock;

    public PostingService(JournalEntryRepository journals, FinancialPeriodRepository periods, AccountRepository accounts,
                          ChartOfAccountsSetup chart, NumberSequenceService numbers, Clock clock) {
        this.journals = journals;
        this.periods = periods;
        this.accounts = accounts;
        this.chart = chart;
        this.numbers = numbers;
        this.clock = clock;
    }

    /** Posts a journal. For a source document already posted, returns the existing journal (idempotent). */
    @Transactional
    public JournalEntry post(Posting posting) {
        if (posting.sourceId() != null) {
            Optional<JournalEntry> existing = journals.findPostedBySource(posting.sourceModule(), posting.sourceId());
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        chart.ensureDefaults();
        FinancialPeriod period = openPeriodFor(posting.date(), posting.automatic());
        LocalDate date = period.contains(posting.date()) ? posting.date() : LocalDate.now(clock);
        JournalEntry journal = new JournalEntry(period.getId(), nextReference(date), date, posting.description(),
                posting.sourceModule(), posting.sourceId(), null, posting.postedBy(), OffsetDateTime.now(clock));
        for (Line line : posting.lines()) {
            Account account = resolve(line);
            if (line.debit() != null && line.debit().signum() != 0) {
                journal.debit(account.getId(), line.debit(), line.description());
            }
            if (line.credit() != null && line.credit().signum() != 0) {
                journal.credit(account.getId(), line.credit(), line.description());
            }
        }
        journal.post(OffsetDateTime.now(clock));
        return journals.saveAndFlush(journal);
    }

    /**
     * Reverses a posted journal with a mirror journal (debits and credits swapped) dated {@code date}; the original
     * becomes REVERSED. Idempotent: a journal is reversed at most once.
     */
    @Transactional
    public JournalEntry reverse(UUID journalId, LocalDate date, String description, String sourceModule, UUID sourceId,
                                UUID by, boolean automatic) {
        JournalEntry original = journals.findDetailed(journalId).orElseThrow(() -> new ResourceNotFoundException("Journal", journalId));
        if (journals.existsByReversalOf(journalId)) {
            throw new BusinessRuleViolationException("JOURNAL_REVERSED", "This journal has already been reversed.");
        }
        FinancialPeriod period = openPeriodFor(date, automatic);
        LocalDate onDate = period.contains(date) ? date : LocalDate.now(clock);
        original.markReversed();
        journals.saveAndFlush(original);
        JournalEntry reversal = new JournalEntry(period.getId(), nextReference(onDate), onDate,
                description == null ? "Reversal of " + original.getReferenceNumber() : description,
                sourceModule, sourceId, original.getId(), by, OffsetDateTime.now(clock));
        for (JournalLine line : original.getLines()) {
            reversal.debit(line.getAccountId(), line.getCredit(), line.getDescription());
            reversal.credit(line.getAccountId(), line.getDebit(), line.getDescription());
        }
        reversal.post(OffsetDateTime.now(clock));
        return journals.saveAndFlush(reversal);
    }

    public Optional<JournalEntry> postedJournalOf(String sourceModule, UUID sourceId) {
        return journals.findPostedBySource(sourceModule, sourceId);
    }

    /**
     * The open period containing the date, locked FOR UPDATE. A missing period is created as the calendar month. A
     * closed period is an error, except for automatic postings, which fall back to today's period.
     */
    FinancialPeriod openPeriodFor(LocalDate date, boolean automatic) {
        FinancialPeriod period = periodOf(date);
        if (!period.isOpen()) {
            LocalDate today = LocalDate.now(clock);
            if (automatic && !period.contains(today)) {
                period = periodOf(today);
            }
            if (!period.isOpen()) {
                throw new BusinessRuleViolationException("PERIOD_CLOSED",
                        "The financial period " + period.getName() + " is closed: no new postings are accepted.");
            }
        }
        return period;
    }

    private FinancialPeriod periodOf(LocalDate date) {
        FinancialPeriod period = periods.findContaining(date).orElseGet(() -> {
            FinancialPeriod month = FinancialPeriod.monthOf(date);
            periods.insertIfAbsent(com.schoolmanagement.shared.domain.UuidV7.generate(),
                    com.schoolmanagement.shared.security.tenant.TenantContext.requireSchoolId(), month.getName(),
                    month.getStartDate(), month.getEndDate());
            return periods.findContaining(date).orElseThrow();
        });
        return periods.lock(period.getId()).orElseThrow();
    }

    private Account resolve(Line line) {
        Account account = line.accountId() != null
                ? accounts.findById(line.accountId()).orElseThrow(() -> new ResourceNotFoundException("Account", line.accountId()))
                : accounts.findByCode(line.accountCode()).orElseThrow(() -> new BusinessRuleViolationException("ACCOUNT_MISSING",
                "Account " + line.accountCode() + " does not exist in the chart of accounts."));
        if (!account.isActive()) {
            throw new BusinessRuleViolationException("ACCOUNT_INACTIVE", "Account " + account.getCode() + " is inactive.");
        }
        return account;
    }

    private String nextReference(LocalDate date) {
        String year = Integer.toString(date.getYear());
        return numbers.nextFormatted(TenantContext.requireSchoolId(), SequenceType.JOURNAL, year, "JV-" + year + "-", 5);
    }
}
