package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.accounting.application.dto.request.AccountingRequests;
import com.schoolmanagement.accounting.application.dto.response.AccountingResponses;
import com.schoolmanagement.accounting.domain.model.FinancialPeriod;
import com.schoolmanagement.accounting.domain.repository.FinancialPeriodRepository;
import com.schoolmanagement.accounting.domain.repository.JournalEntryRepository;
import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Financial periods: monthly periods are created automatically on first posting; custom periods; close and reopen. */
@Service
public class PeriodsUseCase {

    private final FinancialPeriodRepository periods;
    private final JournalEntryRepository journals;
    private final UserNames names;
    private final AuditApi audit;
    private final Clock clock;

    public PeriodsUseCase(FinancialPeriodRepository periods, JournalEntryRepository journals, UserNames names, AuditApi audit,
                          Clock clock) {
        this.periods = periods;
        this.journals = journals;
        this.names = names;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AccountingResponses.Period> list() {
        UserNames.Lookup lookup = names.lookup();
        return periods.findAllNewestFirst().stream().map(p -> toResponse(p, lookup)).toList();
    }

    @Transactional
    public AccountingResponses.Period create(AccountingRequests.PeriodRequest request) {
        if (periods.overlaps(request.startDate(), request.endDate())) {
            throw new BusinessRuleViolationException("PERIOD_OVERLAP", "The dates overlap an existing financial period.");
        }
        FinancialPeriod period = periods.saveAndFlush(new FinancialPeriod(request.name().trim(), request.startDate(), request.endDate()));
        return toResponse(period, names.lookup());
    }

    /** Closes the period (row locked, so a posting in progress finishes first). */
    @Transactional
    public AccountingResponses.Period close(UUID id) {
        FinancialPeriod period = periods.lock(id).orElseThrow(() -> new ResourceNotFoundException("Financial period", id));
        period.close(CurrentUser.userId(), OffsetDateTime.now(clock));
        record(period, AuditAction.UPDATE, "CLOSED");
        return toResponse(period, names.lookup());
    }

    @Transactional
    public AccountingResponses.Period reopen(UUID id) {
        FinancialPeriod period = periods.lock(id).orElseThrow(() -> new ResourceNotFoundException("Financial period", id));
        period.reopen();
        record(period, AuditAction.UPDATE, "REOPENED");
        return toResponse(period, names.lookup());
    }

    private void record(FinancialPeriod period, AuditAction action, String what) {
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), CurrentUser.userId(), action, "accounting",
                "FinancialPeriod", period.getId()).withDetails(Map.of("action", what, "period", period.getName())));
    }

    private AccountingResponses.Period toResponse(FinancialPeriod p, UserNames.Lookup lookup) {
        return new AccountingResponses.Period(p.getId(), p.getName(), p.getStartDate(), p.getEndDate(), p.getStatus().name(),
                p.getClosedAt(), lookup.of(p.getClosedBy()), journals.countByPeriodId(p.getId()));
    }
}
