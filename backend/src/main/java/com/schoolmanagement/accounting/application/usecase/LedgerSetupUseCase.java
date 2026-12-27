package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.accounting.application.dto.request.AccountingRequests;
import com.schoolmanagement.accounting.application.dto.response.AccountingResponses;
import com.schoolmanagement.accounting.domain.model.Account;
import com.schoolmanagement.accounting.domain.model.AccountType;
import com.schoolmanagement.accounting.domain.model.ExpenseCategory;
import com.schoolmanagement.accounting.domain.model.IncomeCategory;
import com.schoolmanagement.accounting.domain.model.LedgerCategory;
import com.schoolmanagement.accounting.domain.repository.AccountRepository;
import com.schoolmanagement.accounting.domain.repository.ExpenseCategoryRepository;
import com.schoolmanagement.accounting.domain.repository.IncomeCategoryRepository;
import com.schoolmanagement.accounting.domain.service.ChartOfAccountsSetup;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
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

/** Chart of accounts and income/expense categories. */
@Service
public class LedgerSetupUseCase {

    private final AccountRepository accounts;
    private final IncomeCategoryRepository incomeCategories;
    private final ExpenseCategoryRepository expenseCategories;
    private final ChartOfAccountsSetup chart;
    private final LedgerReader ledger;
    private final Clock clock;

    public LedgerSetupUseCase(AccountRepository accounts, IncomeCategoryRepository incomeCategories,
                              ExpenseCategoryRepository expenseCategories, ChartOfAccountsSetup chart, LedgerReader ledger,
                              Clock clock) {
        this.accounts = accounts;
        this.incomeCategories = incomeCategories;
        this.expenseCategories = expenseCategories;
        this.chart = chart;
        this.ledger = ledger;
        this.clock = clock;
    }

    @Transactional
    public AccountingResponses.SetupResult applyDefaults() {
        int created = chart.ensureDefaults();
        return new AccountingResponses.SetupResult(created, (int) accounts.count());
    }

    /** Accounts with their balance (normal direction) up to today. */
    @Transactional(readOnly = true)
    public List<AccountingResponses.Account> accounts() {
        Map<UUID, LedgerReader.AccountTotal> totals = ledger.accountTotals(null, LocalDate.now(clock)).stream()
                .collect(Collectors.toMap(LedgerReader.AccountTotal::accountId, Function.identity()));
        return accounts.findAllOrdered().stream().map(a -> toResponse(a, totals.get(a.getId()))).toList();
    }

    @Transactional
    public AccountingResponses.Account createAccount(AccountingRequests.AccountRequest request) {
        if (accounts.existsByCode(request.code().trim())) {
            throw new BusinessRuleViolationException("ACCOUNT_CODE_TAKEN", "Account code " + request.code() + " is already used.");
        }
        checkParent(request.parentId(), request.type());
        Account account = accounts.saveAndFlush(new Account(request.code(), request.name(), request.type(), request.parentId(),
                request.description(), false));
        return toResponse(account, null);
    }

    @Transactional
    public AccountingResponses.Account updateAccount(UUID id, AccountingRequests.AccountRequest request) {
        Account account = accounts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Account", id));
        accounts.findByCode(request.code().trim()).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
            throw new BusinessRuleViolationException("ACCOUNT_CODE_TAKEN", "Account code " + request.code() + " is already used.");
        });
        checkParent(request.parentId(), request.type());
        account.update(request.code(), request.name(), request.type(), request.parentId(), request.description(),
                request.active() == null || request.active());
        return toResponse(account, null);
    }

    private void checkParent(UUID parentId, AccountType type) {
        if (parentId == null) {
            return;
        }
        Account parent = accounts.findById(parentId).orElseThrow(() -> new ResourceNotFoundException("Account", parentId));
        if (parent.getType() != type) {
            throw new BusinessRuleViolationException("ACCOUNT_PARENT", "A sub-account must have the same type as its parent.");
        }
    }

    @Transactional(readOnly = true)
    public AccountingResponses.Categories categories() {
        Map<UUID, Account> byId = accounts.findAll().stream().collect(Collectors.toMap(Account::getId, Function.identity()));
        return new AccountingResponses.Categories(
                incomeCategories.findAllOrdered().stream().map(c -> toResponse(c, byId)).toList(),
                expenseCategories.findAllOrdered().stream().map(c -> toResponse(c, byId)).toList());
    }

    @Transactional
    public AccountingResponses.Category createCategory(boolean income, AccountingRequests.CategoryRequest request) {
        Account account = requireAccount(request.accountId(), income ? AccountType.INCOME : AccountType.EXPENSE);
        boolean taken = income ? incomeCategories.findByName(request.name().trim()).isPresent()
                : expenseCategories.findByName(request.name().trim()).isPresent();
        if (taken) {
            throw new BusinessRuleViolationException("CATEGORY_TAKEN", "A category named " + request.name() + " already exists.");
        }
        LedgerCategory saved = income ? incomeCategories.saveAndFlush(new IncomeCategory(request.name(), account.getId()))
                : expenseCategories.saveAndFlush(new ExpenseCategory(request.name(), account.getId()));
        return toResponse(saved, Map.of(account.getId(), account));
    }

    @Transactional
    public AccountingResponses.Category updateCategory(boolean income, UUID id, AccountingRequests.CategoryRequest request) {
        Account account = requireAccount(request.accountId(), income ? AccountType.INCOME : AccountType.EXPENSE);
        LedgerCategory category = income
                ? incomeCategories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Income category", id))
                : expenseCategories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Expense category", id));
        category.update(request.name(), account.getId());
        return toResponse(category, Map.of(account.getId(), account));
    }

    private Account requireAccount(UUID id, AccountType type) {
        Account account = accounts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Account", id));
        if (account.getType() != type) {
            throw new BusinessRuleViolationException("ACCOUNT_TYPE", "Choose an " + type.name().toLowerCase() + " account.");
        }
        return account;
    }

    static AccountingResponses.Account toResponse(Account a, LedgerReader.AccountTotal total) {
        BigDecimal balance = total == null ? BigDecimal.ZERO : total.balance(a.getType());
        return new AccountingResponses.Account(a.getId(), a.getCode(), a.getName(), a.getType().name(), a.getParentId(),
                a.getDescription(), a.isActive(), a.isSystem(), balance);
    }

    private static AccountingResponses.Category toResponse(LedgerCategory c, Map<UUID, Account> accounts) {
        Account a = c.getAccountId() == null ? null : accounts.get(c.getAccountId());
        return new AccountingResponses.Category(c.getId(), c.getName(), c.getAccountId(), a == null ? null : a.getCode(),
                a == null ? null : a.getName());
    }
}
