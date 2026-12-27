package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.accounting.application.dto.request.AccountingRequests;
import com.schoolmanagement.accounting.application.dto.response.AccountingResponses;
import com.schoolmanagement.accounting.domain.model.Account;
import com.schoolmanagement.accounting.domain.model.AccountType;
import com.schoolmanagement.accounting.domain.model.Budget;
import com.schoolmanagement.accounting.domain.model.BudgetStatus;
import com.schoolmanagement.accounting.domain.repository.AccountRepository;
import com.schoolmanagement.accounting.domain.repository.BudgetRepository;
import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Annual budgets per income/expense account. One approved budget per academic year. */
@Service
public class BudgetsUseCase {

    private final BudgetRepository budgets;
    private final AccountRepository accounts;
    private final CoreApi core;
    private final AuditApi audit;
    private final UserNames names;
    private final Clock clock;

    public BudgetsUseCase(BudgetRepository budgets, AccountRepository accounts, CoreApi core, AuditApi audit, UserNames names,
                          Clock clock) {
        this.budgets = budgets;
        this.accounts = accounts;
        this.core = core;
        this.audit = audit;
        this.names = names;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AccountingResponses.Budget> list() {
        return budgets.findAllNewestFirst().stream().map(b -> toResponse(b, false)).toList();
    }

    @Transactional(readOnly = true)
    public AccountingResponses.Budget get(UUID id) {
        return toResponse(require(id), true);
    }

    @Transactional
    public AccountingResponses.Budget create(AccountingRequests.BudgetRequest request) {
        core.findAcademicYear(request.academicYearId())
                .orElseThrow(() -> new ResourceNotFoundException("Academic year", request.academicYearId()));
        Budget budget = budgets.saveAndFlush(new Budget(request.academicYearId(), request.name(), OffsetDateTime.now(clock)));
        return toResponse(budget, true);
    }

    @Transactional
    public AccountingResponses.Budget update(UUID id, AccountingRequests.BudgetUpdateRequest request) {
        Budget budget = require(id);
        Map<UUID, Account> byId = accountMap();
        Map<UUID, BigDecimal> amounts = new LinkedHashMap<>();
        Map<UUID, String> notes = new HashMap<>();
        for (AccountingRequests.BudgetLine line : request.lines()) {
            Account account = byId.get(line.accountId());
            if (account == null) {
                throw new ResourceNotFoundException("Account", line.accountId());
            }
            if (account.getType() != AccountType.INCOME && account.getType() != AccountType.EXPENSE) {
                throw new BusinessRuleViolationException("BUDGET_ACCOUNT", "Budget lines are for income and expense accounts only ("
                        + account.getCode() + ").");
            }
            if (amounts.put(line.accountId(), line.amount()) != null) {
                throw new BusinessRuleViolationException("BUDGET_DUPLICATE", "Account " + account.getCode() + " appears twice.");
            }
            notes.put(line.accountId(), line.notes());
        }
        budget.rename(request.name());
        budget.replaceItems(amounts, notes);
        budgets.flush();
        return toResponse(budget, true);
    }

    @Transactional
    public AccountingResponses.Budget approve(UUID id) {
        Budget budget = require(id);
        if (budgets.existsByAcademicYearIdAndStatus(budget.getAcademicYearId(), BudgetStatus.APPROVED)) {
            throw new BusinessRuleViolationException("BUDGET_EXISTS", "This academic year already has an approved budget.");
        }
        UUID by = CurrentUser.userId();
        budget.approve(by, OffsetDateTime.now(clock));
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), by, AuditAction.APPROVE, "accounting", "Budget", id)
                .withDetails(Map.of("name", budget.getName(), "total", budget.total().toPlainString())));
        return toResponse(budget, true);
    }

    @Transactional
    public AccountingResponses.Budget close(UUID id) {
        Budget budget = require(id);
        budget.close();
        return toResponse(budget, true);
    }

    Budget require(UUID id) {
        return budgets.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Budget", id));
    }

    private Map<UUID, Account> accountMap() {
        return accounts.findAll().stream().collect(Collectors.toMap(Account::getId, Function.identity()));
    }

    private AccountingResponses.Budget toResponse(Budget b, boolean withLines) {
        Map<UUID, Account> byId = withLines ? accountMap() : Map.of();
        List<AccountingResponses.BudgetLine> lines = withLines ? b.getItems().stream().map(i -> {
            Account a = byId.get(i.getAccountId());
            return new AccountingResponses.BudgetLine(i.getAccountId(), a == null ? "?" : a.getCode(), a == null ? "?" : a.getName(),
                    a == null ? null : a.getType().name(), i.getAllocated(), i.getNotes());
        }).sorted(Comparator.comparing(AccountingResponses.BudgetLine::accountCode)).toList() : List.of();
        String year = core.findAcademicYear(b.getAcademicYearId()).map(CoreApi.AcademicYearSummary::name).orElse(null);
        return new AccountingResponses.Budget(b.getId(), b.getAcademicYearId(), year, b.getName(), b.getStatus().name(), b.total(),
                names.lookup().of(b.getApprovedBy()), b.getApprovedAt(), lines);
    }
}
