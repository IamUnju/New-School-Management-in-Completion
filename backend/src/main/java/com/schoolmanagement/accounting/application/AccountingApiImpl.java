package com.schoolmanagement.accounting.application;

import com.schoolmanagement.accounting.AccountingApi;
import com.schoolmanagement.accounting.application.usecase.LedgerReader;
import com.schoolmanagement.accounting.domain.model.JournalEntry;
import com.schoolmanagement.accounting.domain.service.ChartTemplate;
import com.schoolmanagement.accounting.domain.service.PostingService;
import com.schoolmanagement.shared.domain.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class AccountingApiImpl implements AccountingApi {

    private final PostingService posting;
    private final LedgerReader ledger;
    private final Clock clock;

    AccountingApiImpl(PostingService posting, LedgerReader ledger, Clock clock) {
        this.posting = posting;
        this.ledger = ledger;
        this.clock = clock;
    }

    @Override
    public Optional<String> journalReferenceOf(String sourceModule, UUID sourceId) {
        return posting.postedJournalOf(sourceModule, sourceId).map(JournalEntry::getReferenceNumber);
    }

    @Override
    public CashPosition cashPosition() {
        BigDecimal cash = Money.ZERO;
        BigDecimal bank = Money.ZERO;
        BigDecimal mobile = Money.ZERO;
        for (LedgerReader.AccountTotal t : ledger.accountTotals(null, LocalDate.now(clock))) {
            switch (t.code()) {
                case ChartTemplate.CASH -> cash = t.balance();
                case ChartTemplate.BANK -> bank = t.balance();
                case ChartTemplate.MOBILE -> mobile = t.balance();
                default -> {
                }
            }
        }
        return new CashPosition(cash, bank, mobile);
    }
}
