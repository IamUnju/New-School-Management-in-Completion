package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.accounting.application.dto.response.FinancialReport;
import com.schoolmanagement.accounting.application.dto.response.FinancialReport.Column;
import com.schoolmanagement.accounting.application.dto.response.FinancialReport.Figure;
import com.schoolmanagement.accounting.application.dto.response.FinancialReport.Row;
import com.schoolmanagement.accounting.application.dto.response.FinancialReport.Section;
import com.schoolmanagement.accounting.domain.model.AccountType;
import com.schoolmanagement.accounting.domain.model.Budget;
import com.schoolmanagement.accounting.domain.model.BudgetItem;
import com.schoolmanagement.accounting.domain.model.ExpenseCategory;
import com.schoolmanagement.accounting.domain.model.ExpensePayment;
import com.schoolmanagement.accounting.domain.model.ExpenseRecord;
import com.schoolmanagement.accounting.domain.repository.ExpenseCategoryRepository;
import com.schoolmanagement.accounting.domain.repository.ExpensePaymentRepository;
import com.schoolmanagement.accounting.domain.repository.ExpenseRecordRepository;
import com.schoolmanagement.accounting.domain.service.ChartTemplate;
import com.schoolmanagement.accounting.domain.service.PostingService;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Financial reports, all computed from posted journals (the single source of truth). Each returns the same
 * {@link FinancialReport} shape, rendered on screen and exported to PDF and Excel.
 */
@Service
@Transactional(readOnly = true)
public class FinancialReportsUseCase {

    public static final List<String> CODES = List.of("INCOME_STATEMENT", "BALANCE_SHEET", "TRIAL_BALANCE", "CASH_FLOW",
            "EXPENSES", "BUDGET_VS_ACTUAL", "REVENUE");

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
    private static final Map<String, String> SOURCE_LABELS = Map.of(
            PostingService.FEE_PAYMENT, "Fee collections",
            PostingService.FEE_REVERSAL, "Fee payment reversals",
            PostingService.PAYROLL, "Salaries paid",
            PostingService.EXPENSE_PAYMENT, "Expenses paid",
            PostingService.INCOME, "Other income",
            PostingService.MANUAL, "Manual journals",
            PostingService.REVERSAL, "Reversed manual journals");

    private final LedgerReader ledger;
    private final BudgetsUseCase budgets;
    private final ExpenseRecordRepository expenses;
    private final ExpensePaymentRepository expensePayments;
    private final ExpenseCategoryRepository expenseCategories;
    private final CoreApi core;
    private final Clock clock;

    public FinancialReportsUseCase(LedgerReader ledger, BudgetsUseCase budgets, ExpenseRecordRepository expenses,
                                   ExpensePaymentRepository expensePayments, ExpenseCategoryRepository expenseCategories, CoreApi core,
                                   Clock clock) {
        this.ledger = ledger;
        this.budgets = budgets;
        this.expenses = expenses;
        this.expensePayments = expensePayments;
        this.expenseCategories = expenseCategories;
        this.core = core;
        this.clock = clock;
    }

    /** Dispatches by report code. {@code from} may be null for point-in-time reports; {@code budgetId} for budget vs actual. */
    public FinancialReport report(String code, LocalDate from, LocalDate to, UUID budgetId) {
        LocalDate end = to == null ? LocalDate.now(clock) : to;
        LocalDate start = from == null ? end.withDayOfYear(1) : from;
        if (start.isAfter(end)) {
            throw new BusinessRuleViolationException("REPORT_DATES", "The start date is after the end date.");
        }
        return switch (code.toUpperCase()) {
            case "INCOME_STATEMENT" -> incomeStatement(start, end);
            case "BALANCE_SHEET" -> balanceSheet(end);
            case "TRIAL_BALANCE" -> trialBalance(end);
            case "CASH_FLOW" -> cashFlow(start, end);
            case "EXPENSES" -> expenseReport(start, end);
            case "BUDGET_VS_ACTUAL" -> {
                if (budgetId == null) {
                    throw new BusinessRuleViolationException("BUDGET_REQUIRED", "Choose a budget.");
                }
                yield budgetVsActual(budgetId);
            }
            case "REVENUE" -> revenueAnalysis(start, end);
            default -> throw new BusinessRuleViolationException("REPORT_UNKNOWN", "Unknown report " + code + ".");
        };
    }

    public FinancialReport incomeStatement(LocalDate from, LocalDate to) {
        List<LedgerReader.AccountTotal> totals = ledger.accountTotals(from, to);
        Section income = section("Income", totals, AccountType.INCOME, "Total income");
        Section expense = section("Expenses", totals, AccountType.EXPENSE, "Total expenses");
        BigDecimal totalIncome = income.total().values().get(0);
        BigDecimal totalExpense = expense.total().values().get(0);
        return report("INCOME_STATEMENT", "Income statement", from, to, List.of(Column.money("Amount")), List.of(income, expense),
                List.of(new Figure("Total income", totalIncome), new Figure("Total expenses", totalExpense),
                        new Figure("Surplus / (deficit)", totalIncome.subtract(totalExpense))));
    }

    public FinancialReport balanceSheet(LocalDate asOf) {
        List<LedgerReader.AccountTotal> totals = ledger.accountTotals(null, asOf);
        Section assets = section("Assets", totals, AccountType.ASSET, "Total assets");
        Section liabilities = section("Liabilities", totals, AccountType.LIABILITY, "Total liabilities");
        BigDecimal surplus = sum(totals, AccountType.INCOME).subtract(sum(totals, AccountType.EXPENSE));
        List<Row> equityRows = new ArrayList<>(rows(totals, AccountType.EQUITY));
        equityRows.add(new Row(null, "Accumulated surplus / (deficit)", List.of(surplus)));
        BigDecimal equityTotal = sum(totals, AccountType.EQUITY).add(surplus);
        Section equity = new Section("Equity", equityRows, new Row(null, "Total equity", List.of(equityTotal)));
        BigDecimal totalAssets = assets.total().values().get(0);
        BigDecimal totalClaims = liabilities.total().values().get(0).add(equityTotal);
        return report("BALANCE_SHEET", "Balance sheet", null, asOf, List.of(Column.money("Amount")), List.of(assets, liabilities, equity),
                List.of(new Figure("Total assets", totalAssets), new Figure("Total liabilities and equity", totalClaims),
                        new Figure("Difference", totalAssets.subtract(totalClaims))));
    }

    public FinancialReport trialBalance(LocalDate asOf) {
        List<Row> rows = new ArrayList<>();
        BigDecimal debit = Money.ZERO;
        BigDecimal credit = Money.ZERO;
        for (LedgerReader.AccountTotal t : ledger.accountTotals(null, asOf)) {
            BigDecimal net = t.debit().subtract(t.credit());
            if (net.signum() == 0) {
                continue;
            }
            BigDecimal d = net.signum() > 0 ? net : null;
            BigDecimal c = net.signum() < 0 ? net.negate() : null;
            rows.add(new Row(t.code(), t.code() + " " + t.name(), Arrays.asList(d, c)));
            debit = debit.add(d == null ? BigDecimal.ZERO : d);
            credit = credit.add(c == null ? BigDecimal.ZERO : c);
        }
        return report("TRIAL_BALANCE", "Trial balance", null, asOf, List.of(Column.money("Debit"), Column.money("Credit")),
                List.of(new Section("Accounts", rows, new Row(null, "Total", List.of(debit, credit)))),
                List.of(new Figure("Total debits", debit), new Figure("Total credits", credit)));
    }

    public FinancialReport cashFlow(LocalDate from, LocalDate to) {
        BigDecimal opening = ledger.accountTotals(null, from.minusDays(1)).stream()
                .filter(t -> ChartTemplate.CASH_ACCOUNTS.contains(t.code())).map(LedgerReader.AccountTotal::balance)
                .reduce(Money.ZERO, BigDecimal::add);
        Map<String, BigDecimal> in = new LinkedHashMap<>();
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        for (LedgerReader.CashMovement m : ledger.cashMovements(ChartTemplate.CASH_ACCOUNTS, from, to)) {
            String label = SOURCE_LABELS.getOrDefault(m.sourceModule(), m.sourceModule());
            if (m.amount().signum() > 0) {
                in.merge(label, m.amount(), BigDecimal::add);
            } else {
                out.merge(label, m.amount().negate(), BigDecimal::add);
            }
        }
        BigDecimal received = in.values().stream().reduce(Money.ZERO, BigDecimal::add);
        BigDecimal paid = out.values().stream().reduce(Money.ZERO, BigDecimal::add);
        List<Row> balances = ledger.accountTotals(null, to).stream().filter(t -> ChartTemplate.CASH_ACCOUNTS.contains(t.code()))
                .map(t -> new Row(t.code(), t.name(), List.of(t.balance()))).toList();
        BigDecimal closing = opening.add(received).subtract(paid);
        return report("CASH_FLOW", "Cash flow statement", from, to, List.of(Column.money("Amount")),
                List.of(new Section("Cash received", toRows(in), new Row(null, "Total received", List.of(received))),
                        new Section("Cash paid", toRows(out), new Row(null, "Total paid", List.of(paid))),
                        new Section("Closing balances", balances, new Row(null, "Closing cash", List.of(closing)))),
                List.of(new Figure("Opening cash", opening), new Figure("Net change", received.subtract(paid)),
                        new Figure("Closing cash", closing)));
    }

    public FinancialReport expenseReport(LocalDate from, LocalDate to) {
        List<LedgerReader.AccountTotal> totals = ledger.accountTotals(from, to);
        BigDecimal total = sum(totals, AccountType.EXPENSE);
        List<Row> byAccount = totals.stream().filter(t -> t.type() == AccountType.EXPENSE && t.balance().signum() != 0)
                .map(t -> new Row(t.code(), t.code() + " " + t.name(), List.of(t.balance(), percent(t.balance(), total)))).toList();
        Map<UUID, ExpenseCategory> categories = expenseCategories.findAll().stream()
                .collect(Collectors.toMap(ExpenseCategory::getId, Function.identity()));
        List<ExpenseRecord> records = expenses.search(from, to, null, Pageable.unpaged()).getContent().stream()
                .sorted((a, b) -> a.getDate().compareTo(b.getDate())).toList();
        Map<UUID, BigDecimal> paid = expensePayments.findByExpenses(records.stream().map(ExpenseRecord::getId).toList()).stream()
                .collect(Collectors.groupingBy(ExpensePayment::getExpenseId,
                        Collectors.reducing(BigDecimal.ZERO, ExpensePayment::getAmount, BigDecimal::add)));
        BigDecimal billed = Money.ZERO;
        BigDecimal paidTotal = Money.ZERO;
        List<Row> recordRows = new ArrayList<>();
        for (ExpenseRecord e : records) {
            ExpenseCategory c = categories.get(e.getCategoryId());
            BigDecimal p = paid.getOrDefault(e.getId(), BigDecimal.ZERO);
            recordRows.add(new Row(null, e.getDate() + " · " + (c == null ? "" : c.getName())
                    + (e.getSupplier() == null ? "" : " · " + e.getSupplier()), Arrays.asList(e.getAmount(), p)));
            billed = billed.add(e.getAmount());
            paidTotal = paidTotal.add(p);
        }
        return report("EXPENSES", "Expense report", from, to, List.of(Column.money("Amount"), Column.money("Paid / %")),
                List.of(new Section("Expenses by account (ledger)", byAccount, new Row(null, "Total expenses", Arrays.asList(total, null))),
                        new Section("Expense bills recorded", recordRows, new Row(null, "Total", List.of(billed, paidTotal)))),
                List.of(new Figure("Total expenses (ledger)", total), new Figure("Bills recorded", billed),
                        new Figure("Unpaid bills", billed.subtract(paidTotal))));
    }

    public FinancialReport budgetVsActual(UUID budgetId) {
        Budget budget = budgets.require(budgetId);
        CoreApi.AcademicYearSummary year = core.findAcademicYear(budget.getAcademicYearId())
                .orElseThrow(() -> new BusinessRuleViolationException("YEAR_MISSING", "The budget's academic year no longer exists."));
        Map<UUID, LedgerReader.AccountTotal> totals = ledger.accountTotals(year.startDate(), year.endDate()).stream()
                .collect(Collectors.toMap(LedgerReader.AccountTotal::accountId, Function.identity()));
        List<Section> sections = new ArrayList<>();
        List<Figure> summary = new ArrayList<>();
        for (AccountType type : List.of(AccountType.INCOME, AccountType.EXPENSE)) {
            List<Row> rows = new ArrayList<>();
            BigDecimal budgeted = Money.ZERO;
            BigDecimal actual = Money.ZERO;
            for (BudgetItem item : budget.getItems()) {
                LedgerReader.AccountTotal t = totals.get(item.getAccountId());
                if (t == null || t.type() != type) {
                    continue;
                }
                BigDecimal a = t.balance();
                BigDecimal variance = type == AccountType.EXPENSE ? item.getAllocated().subtract(a) : a.subtract(item.getAllocated());
                rows.add(new Row(t.code(), t.code() + " " + t.name(), List.of(item.getAllocated(), a, variance, percent(a, item.getAllocated()))));
                budgeted = budgeted.add(item.getAllocated());
                actual = actual.add(a);
            }
            rows.sort((x, y) -> x.code().compareTo(y.code()));
            BigDecimal variance = type == AccountType.EXPENSE ? budgeted.subtract(actual) : actual.subtract(budgeted);
            String label = type == AccountType.INCOME ? "Income" : "Expenses";
            sections.add(new Section(label, rows, new Row(null, "Total " + label.toLowerCase(),
                    List.of(budgeted, actual, variance, percent(actual, budgeted)))));
            summary.add(new Figure(label + " budget", budgeted));
            summary.add(new Figure(label + " actual", actual));
        }
        return report("BUDGET_VS_ACTUAL", "Budget vs actual — " + budget.getName(), year.startDate(), year.endDate(),
                List.of(Column.money("Budget"), Column.money("Actual"), Column.money("Variance"), Column.percent("% used")),
                sections, summary);
    }

    public FinancialReport revenueAnalysis(LocalDate from, LocalDate to) {
        List<LedgerReader.MonthlyAmount> amounts = ledger.monthly(AccountType.INCOME, from, to);
        TreeSet<LocalDate> months = new TreeSet<>();
        for (LocalDate m = from.withDayOfMonth(1); !m.isAfter(to); m = m.plusMonths(1)) {
            months.add(m);
        }
        List<LocalDate> monthList = new ArrayList<>(months);
        Map<String, BigDecimal[]> byAccount = new LinkedHashMap<>();
        BigDecimal[] totals = zeros(monthList.size() + 1);
        for (LedgerReader.MonthlyAmount a : amounts) {
            BigDecimal[] row = byAccount.computeIfAbsent(a.code() + " " + a.name(), k -> zeros(monthList.size() + 1));
            int index = monthList.indexOf(a.month());
            if (index >= 0) {
                row[index] = row[index].add(a.amount());
                row[monthList.size()] = row[monthList.size()].add(a.amount());
                totals[index] = totals[index].add(a.amount());
                totals[monthList.size()] = totals[monthList.size()].add(a.amount());
            }
        }
        List<Column> columns = new ArrayList<>(monthList.stream().map(m -> Column.money(MONTH.format(m))).toList());
        columns.add(Column.money("Total"));
        List<Row> rows = byAccount.entrySet().stream().map(e -> new Row(e.getKey().split(" ")[0], e.getKey(), List.of(e.getValue()))).toList();
        BigDecimal grand = totals[monthList.size()];
        List<Row> shares = byAccount.entrySet().stream().map(e -> new Row(null, e.getKey(),
                List.of(percent(e.getValue()[monthList.size()], grand)))).toList();
        List<Figure> summary = new ArrayList<>();
        summary.add(new Figure("Total income", grand));
        summary.add(new Figure("Average per month", monthList.isEmpty() ? Money.ZERO
                : grand.divide(BigDecimal.valueOf(monthList.size()), 2, RoundingMode.HALF_UP)));
        shares.forEach(r -> summary.add(new Figure("Share — " + r.label() + " (%)", r.values().get(0))));
        return report("REVENUE", "Revenue analysis", from, to, columns,
                List.of(new Section("Income by month", rows, new Row(null, "Total", List.of(totals)))), summary);
    }

    // ---- helpers

    private Section section(String heading, List<LedgerReader.AccountTotal> totals, AccountType type, String totalLabel) {
        return new Section(heading, rows(totals, type), new Row(null, totalLabel, List.of(sum(totals, type))));
    }

    private static List<Row> rows(List<LedgerReader.AccountTotal> totals, AccountType type) {
        return totals.stream().filter(t -> t.type() == type && t.balance().signum() != 0)
                .map(t -> new Row(t.code(), t.code() + " " + t.name(), List.of(t.balance()))).toList();
    }

    private static BigDecimal sum(List<LedgerReader.AccountTotal> totals, AccountType type) {
        return totals.stream().filter(t -> t.type() == type).map(LedgerReader.AccountTotal::balance).reduce(Money.ZERO, BigDecimal::add);
    }

    private static List<Row> toRows(Map<String, BigDecimal> values) {
        return values.entrySet().stream().map(e -> new Row(null, e.getKey(), List.of(e.getValue()))).toList();
    }

    static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() == 0) {
            return null;
        }
        return part.multiply(Money.HUNDRED).divide(whole, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal[] zeros(int n) {
        BigDecimal[] values = new BigDecimal[n];
        Arrays.fill(values, Money.ZERO);
        return values;
    }

    private FinancialReport report(String code, String title, LocalDate from, LocalDate to, List<Column> columns,
                                   List<Section> sections, List<Figure> summary) {
        var school = core.findSchool(TenantContext.requireSchoolId());
        return new FinancialReport(code, title, school.map(CoreApi.SchoolSummary::name).orElse(""),
                school.map(CoreApi.SchoolSummary::currencyCode).orElse(Money.DEFAULT_CURRENCY), from, to, columns, sections, summary);
    }
}
