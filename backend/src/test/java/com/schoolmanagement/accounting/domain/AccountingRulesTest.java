package com.schoolmanagement.accounting.domain;

import com.schoolmanagement.accounting.domain.model.Account;
import com.schoolmanagement.accounting.domain.model.AccountType;
import com.schoolmanagement.accounting.domain.model.Budget;
import com.schoolmanagement.accounting.domain.model.BudgetStatus;
import com.schoolmanagement.accounting.domain.model.CashAccount;
import com.schoolmanagement.accounting.domain.model.ExpenseRecord;
import com.schoolmanagement.accounting.domain.model.ExpenseRequest;
import com.schoolmanagement.accounting.domain.model.ExpenseRequestStatus;
import com.schoolmanagement.accounting.domain.model.FinancialPeriod;
import com.schoolmanagement.accounting.domain.service.ChartTemplate;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountingRulesTest {

    @Test
    void paymentMethodsMapToCashAccounts() {
        assertThat(CashAccount.ofPaymentMethod("CASH")).isEqualTo(CashAccount.CASH);
        assertThat(CashAccount.ofPaymentMethod("BANK")).isEqualTo(CashAccount.BANK);
        assertThat(CashAccount.ofPaymentMethod("GEPG")).isEqualTo(CashAccount.BANK);
        assertThat(CashAccount.ofPaymentMethod("MPESA")).isEqualTo(CashAccount.MOBILE);
        assertThat(CashAccount.ofPaymentMethod("HALOPESA")).isEqualTo(CashAccount.MOBILE);
        assertThat(ChartTemplate.cashAccountCode(CashAccount.MOBILE)).isEqualTo("1020");
    }

    @Test
    void payrollComponentsMapToLiabilities() {
        assertThat(ChartTemplate.payrollLiability("PAYE")).isEqualTo("2100");
        assertThat(ChartTemplate.payrollLiability("NSSF")).isEqualTo("2110");
        assertThat(ChartTemplate.payrollLiability("NSSF_ER")).isEqualTo("2110");
        assertThat(ChartTemplate.payrollLiability("sdl")).isEqualTo("2130");
        assertThat(ChartTemplate.payrollLiability("LOAN")).isEqualTo("2190");
    }

    @Test
    void templateHasUniqueCodesAndEveryCategoryPointsToAnAccountOfTheRightType() {
        Map<String, AccountType> types = new HashMap<>();
        ChartTemplate.ACCOUNTS.forEach(a -> assertThat(types.put(a.code(), a.type())).isNull());
        ChartTemplate.INCOME_CATEGORIES.forEach(c -> assertThat(types.get(c.accountCode())).isEqualTo(AccountType.INCOME));
        ChartTemplate.EXPENSE_CATEGORIES.forEach(c -> assertThat(types.get(c.accountCode())).isEqualTo(AccountType.EXPENSE));
        assertThat(new HashSet<>(ChartTemplate.CASH_ACCOUNTS)).allMatch(code -> types.get(code) == AccountType.ASSET);
    }

    @Test
    void systemAccountsKeepCodeAndType() {
        Account cash = new Account("1000", "Cash", AccountType.ASSET, null, null, true);
        cash.update("1000", "Petty cash", AccountType.ASSET, null, null, true);
        assertThat(cash.getName()).isEqualTo("Petty cash");
        assertThatThrownBy(() -> cash.update("1001", "Cash", AccountType.ASSET, null, null, true)).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> cash.update("1000", "Cash", AccountType.ASSET, null, null, false)).isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void monthlyPeriodsAndClosing() {
        FinancialPeriod feb = FinancialPeriod.monthOf(LocalDate.of(2028, 2, 14));
        assertThat(feb.getName()).isEqualTo("February 2028");
        assertThat(feb.getEndDate()).isEqualTo(LocalDate.of(2028, 2, 29));
        assertThat(feb.contains(LocalDate.of(2028, 3, 1))).isFalse();
        feb.close(UUID.randomUUID(), OffsetDateTime.now());
        assertThat(feb.isOpen()).isFalse();
        assertThatThrownBy(() -> feb.close(UUID.randomUUID(), OffsetDateTime.now())).isInstanceOf(BusinessRuleViolationException.class);
        feb.reopen();
        assertThat(feb.isOpen()).isTrue();
        assertThatThrownBy(() -> new FinancialPeriod("x", LocalDate.of(2028, 2, 2), LocalDate.of(2028, 2, 1)))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void expensesFollowTheirRequest() {
        UUID requester = UUID.randomUUID();
        LocalDate today = com.schoolmanagement.shared.domain.SchoolTime.today();
        ExpenseRequest request = new ExpenseRequest(requester, new BigDecimal("100000"), "Chalk", null, null, OffsetDateTime.now());
        assertThatThrownBy(() -> new ExpenseRecord(request, UUID.randomUUID(), new BigDecimal("100000"), today, null, null,
                requester, OffsetDateTime.now())).hasMessageContaining("approved");
        assertThatThrownBy(() -> request.cancel(UUID.randomUUID(), OffsetDateTime.now())).isInstanceOf(BusinessRuleViolationException.class);
        request.approve(UUID.randomUUID(), "ok", OffsetDateTime.now());
        assertThat(request.getStatus()).isEqualTo(ExpenseRequestStatus.APPROVED);
        assertThatThrownBy(() -> request.reject(UUID.randomUUID(), "no", OffsetDateTime.now())).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> new ExpenseRecord(request, UUID.randomUUID(), new BigDecimal("100000.01"), today, null,
                null, requester, OffsetDateTime.now())).hasMessageContaining("more than the approved");
        ExpenseRecord bill = new ExpenseRecord(request, UUID.randomUUID(), new BigDecimal("90000"), today, null, "Shop",
                requester, OffsetDateTime.now());
        assertThat(bill.getAmount()).isEqualByComparingTo("90000");
    }

    @Test
    void budgetsAreEditedOnlyAsDrafts() {
        Budget budget = new Budget(UUID.randomUUID(), "2028", OffsetDateTime.now());
        assertThatThrownBy(() -> budget.approve(UUID.randomUUID(), OffsetDateTime.now())).hasMessageContaining("at least one");
        UUID utilities = UUID.randomUUID();
        UUID fuel = UUID.randomUUID();
        budget.replaceItems(Map.of(utilities, new BigDecimal("100"), fuel, new BigDecimal("50")), Map.of());
        budget.replaceItems(Map.of(utilities, new BigDecimal("120")), Map.of(utilities, "more"));
        assertThat(budget.getItems()).hasSize(1);
        assertThat(budget.total()).isEqualByComparingTo("120");
        assertThatThrownBy(() -> budget.replaceItems(Map.of(utilities, new BigDecimal("-1")), Map.of()))
                .isInstanceOf(BusinessRuleViolationException.class);
        budget.approve(UUID.randomUUID(), OffsetDateTime.now());
        assertThat(budget.getStatus()).isEqualTo(BudgetStatus.APPROVED);
        assertThatThrownBy(() -> budget.rename("x")).isInstanceOf(BusinessRuleViolationException.class);
        budget.close();
        assertThat(budget.getStatus()).isEqualTo(BudgetStatus.CLOSED);
    }
}
