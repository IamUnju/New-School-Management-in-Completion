package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.accounting.application.dto.request.AccountingRequests;
import com.schoolmanagement.accounting.application.dto.response.AccountingResponses;
import com.schoolmanagement.accounting.domain.model.IncomeCategory;
import com.schoolmanagement.accounting.domain.model.IncomeRecord;
import com.schoolmanagement.accounting.domain.model.JournalEntry;
import com.schoolmanagement.accounting.domain.repository.IncomeCategoryRepository;
import com.schoolmanagement.accounting.domain.repository.IncomeRecordRepository;
import com.schoolmanagement.accounting.domain.repository.JournalEntryRepository;
import com.schoolmanagement.accounting.domain.service.ChartTemplate;
import com.schoolmanagement.accounting.domain.service.PostingService;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Other income: recorded and posted at once (Dr cash/bank/mobile, Cr the category's income account). */
@Service
public class IncomeUseCase {

    private final IncomeRecordRepository incomes;
    private final IncomeCategoryRepository categories;
    private final JournalEntryRepository journals;
    private final PostingService posting;
    private final UserNames names;
    private final Clock clock;

    public IncomeUseCase(IncomeRecordRepository incomes, IncomeCategoryRepository categories, JournalEntryRepository journals,
                         PostingService posting, UserNames names, Clock clock) {
        this.incomes = incomes;
        this.categories = categories;
        this.journals = journals;
        this.posting = posting;
        this.names = names;
        this.clock = clock;
    }

    @Transactional
    public AccountingResponses.Income record(AccountingRequests.IncomeRequest request) {
        IncomeCategory category = categories.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Income category", request.categoryId()));
        UUID by = CurrentUser.userId();
        IncomeRecord income = incomes.saveAndFlush(new IncomeRecord(category.getId(), request.amount(), request.date(),
                request.description(), request.receivedInto(), request.reference(), by, OffsetDateTime.now(clock)));
        String text = category.getName() + (request.description() == null || request.description().isBlank() ? "" : ": " + request.description().trim());
        List<PostingService.Line> lines = List.of(
                PostingService.Line.debit(ChartTemplate.cashAccountCode(request.receivedInto()), request.amount(), text),
                category.getAccountId() != null ? PostingService.Line.credit(category.getAccountId(), request.amount(), text)
                        : PostingService.Line.credit(ChartTemplate.OTHER_INCOME, request.amount(), text));
        JournalEntry journal = posting.post(new PostingService.Posting(request.date(), "Income — " + text, PostingService.INCOME,
                income.getId(), lines, by, false));
        income.posted(journal.getId());
        return toResponse(income, Map.of(category.getId(), category), names.lookup());
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountingResponses.Income> search(LocalDate from, LocalDate to, UUID categoryId, Pageable pageable) {
        Map<UUID, IncomeCategory> byId = categories.findAll().stream().collect(Collectors.toMap(IncomeCategory::getId, Function.identity()));
        UserNames.Lookup lookup = names.lookup();
        return PageResponse.from(incomes.search(from == null ? LedgerReader.BEGINNING : from, to == null ? LedgerReader.END : to, categoryId, pageable), i -> toResponse(i, byId, lookup));
    }

    private AccountingResponses.Income toResponse(IncomeRecord i, Map<UUID, IncomeCategory> categories, UserNames.Lookup lookup) {
        IncomeCategory c = categories.get(i.getCategoryId());
        String reference = i.getJournalId() == null ? null : journals.findById(i.getJournalId()).map(JournalEntry::getReferenceNumber).orElse(null);
        return new AccountingResponses.Income(i.getId(), i.getCategoryId(), c == null ? null : c.getName(), i.getAmount(), i.getDate(),
                i.getReceivedInto().name(), i.getReference(), i.getDescription(), i.getJournalId(), reference, lookup.of(i.getCreatedBy()));
    }
}
