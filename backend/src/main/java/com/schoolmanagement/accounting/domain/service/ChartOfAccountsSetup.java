package com.schoolmanagement.accounting.domain.service;

import com.schoolmanagement.accounting.domain.model.Account;
import com.schoolmanagement.accounting.domain.model.ExpenseCategory;
import com.schoolmanagement.accounting.domain.model.IncomeCategory;
import com.schoolmanagement.accounting.domain.repository.AccountRepository;
import com.schoolmanagement.accounting.domain.repository.ExpenseCategoryRepository;
import com.schoolmanagement.accounting.domain.repository.IncomeCategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Creates the default chart of accounts and categories for the current school where missing (idempotent: on school
 * registration, on the first posting and from the set-up screen). Existing accounts are never changed.
 */
@Service
public class ChartOfAccountsSetup {

    private final AccountRepository accounts;
    private final IncomeCategoryRepository incomeCategories;
    private final ExpenseCategoryRepository expenseCategories;

    public ChartOfAccountsSetup(AccountRepository accounts, IncomeCategoryRepository incomeCategories,
                                ExpenseCategoryRepository expenseCategories) {
        this.accounts = accounts;
        this.incomeCategories = incomeCategories;
        this.expenseCategories = expenseCategories;
    }

    /** @return number of accounts created */
    @Transactional
    public int ensureDefaults() {
        if (accounts.existsByCode(ChartTemplate.OTHER_EXPENSES) && accounts.existsByCode(ChartTemplate.CASH)) {
            return 0;
        }
        Map<String, UUID> ids = new HashMap<>();
        accounts.findAll().forEach(a -> ids.put(a.getCode(), a.getId()));
        int created = 0;
        for (ChartTemplate.AccountDef def : ChartTemplate.ACCOUNTS) {
            if (!ids.containsKey(def.code())) {
                Account account = accounts.save(new Account(def.code(), def.name(), def.type(), null, def.description(), def.system()));
                ids.put(def.code(), account.assignId());
                created++;
            }
        }
        accounts.flush();
        for (ChartTemplate.CategoryDef def : ChartTemplate.INCOME_CATEGORIES) {
            if (incomeCategories.findByName(def.name()).isEmpty()) {
                incomeCategories.save(new IncomeCategory(def.name(), ids.get(def.accountCode())));
            }
        }
        for (ChartTemplate.CategoryDef def : ChartTemplate.EXPENSE_CATEGORIES) {
            if (expenseCategories.findByName(def.name()).isEmpty()) {
                expenseCategories.save(new ExpenseCategory(def.name(), ids.get(def.accountCode())));
            }
        }
        incomeCategories.flush();
        expenseCategories.flush();
        return created;
    }
}
