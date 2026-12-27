package com.schoolmanagement.accounting.domain.service;

import com.schoolmanagement.accounting.domain.model.AccountType;
import com.schoolmanagement.accounting.domain.model.CashAccount;

import java.util.List;
import java.util.Map;

/**
 * The default chart of accounts of a Tanzanian school, its income and expense categories, and the accounts that
 * automatic postings use. Codes of system accounts never change.
 */
public final class ChartTemplate {

    private ChartTemplate() {
    }

    public record AccountDef(String code, String name, AccountType type, boolean system, String description) {
    }

    public record CategoryDef(String name, String accountCode) {
    }

    public static final String CASH = "1000";
    public static final String BANK = "1010";
    public static final String MOBILE = "1020";
    public static final String FEES_RECEIVABLE = "1100";
    public static final String ACCOUNTS_PAYABLE = "2000";
    public static final String PAYE_PAYABLE = "2100";
    public static final String NSSF_PAYABLE = "2110";
    public static final String WCF_PAYABLE = "2120";
    public static final String SDL_PAYABLE = "2130";
    public static final String HESLB_PAYABLE = "2140";
    public static final String OTHER_DEDUCTIONS_PAYABLE = "2190";
    public static final String ACCUMULATED_FUND = "3000";
    public static final String FEE_INCOME = "4000";
    public static final String OTHER_INCOME = "4200";
    public static final String SALARIES = "5000";
    public static final String EMPLOYER_CONTRIBUTIONS = "5010";
    public static final String OTHER_EXPENSES = "5900";

    public static final List<AccountDef> ACCOUNTS = List.of(
            new AccountDef(CASH, "Cash on hand", AccountType.ASSET, true, "Cash received and paid at the school office"),
            new AccountDef(BANK, "Bank account", AccountType.ASSET, true, "Bank deposits, transfers and GePG"),
            new AccountDef(MOBILE, "Mobile money", AccountType.ASSET, true, "M-Pesa, Mixx by Yas, Airtel Money, HaloPesa"),
            new AccountDef(FEES_RECEIVABLE, "Fees receivable", AccountType.ASSET, true, "Fees billed and not yet paid (if accrued)"),
            new AccountDef("1500", "Property and equipment", AccountType.ASSET, false, null),
            new AccountDef(ACCOUNTS_PAYABLE, "Accounts payable", AccountType.LIABILITY, true, "Bills owed to suppliers"),
            new AccountDef(PAYE_PAYABLE, "PAYE payable", AccountType.LIABILITY, true, "Income tax withheld, owed to TRA"),
            new AccountDef(NSSF_PAYABLE, "NSSF payable", AccountType.LIABILITY, true, "Employee and employer pension contributions"),
            new AccountDef(WCF_PAYABLE, "WCF payable", AccountType.LIABILITY, true, "Workers Compensation Fund"),
            new AccountDef(SDL_PAYABLE, "SDL payable", AccountType.LIABILITY, true, "Skills Development Levy"),
            new AccountDef(HESLB_PAYABLE, "HESLB payable", AccountType.LIABILITY, true, "Student loan repayments withheld"),
            new AccountDef(OTHER_DEDUCTIONS_PAYABLE, "Other payroll deductions payable", AccountType.LIABILITY, true,
                    "Loans, SACCOs, unions and other deductions"),
            new AccountDef(ACCUMULATED_FUND, "Accumulated fund", AccountType.EQUITY, true, "Owners' fund and past surpluses"),
            new AccountDef("3100", "Opening balances", AccountType.EQUITY, false, null),
            new AccountDef(FEE_INCOME, "School fee income", AccountType.INCOME, true, "Tuition, boarding and other fees"),
            new AccountDef("4100", "Donations and grants", AccountType.INCOME, false, null),
            new AccountDef(OTHER_INCOME, "Other income", AccountType.INCOME, true, null),
            new AccountDef("4300", "Sales of uniforms and books", AccountType.INCOME, false, null),
            new AccountDef(SALARIES, "Salaries and wages", AccountType.EXPENSE, true, "Gross pay of all staff"),
            new AccountDef(EMPLOYER_CONTRIBUTIONS, "Employer statutory contributions", AccountType.EXPENSE, true, "NSSF, WCF, SDL"),
            new AccountDef("5100", "Teaching and learning materials", AccountType.EXPENSE, false, null),
            new AccountDef("5200", "Utilities", AccountType.EXPENSE, false, "Electricity, water, internet"),
            new AccountDef("5300", "Repairs and maintenance", AccountType.EXPENSE, false, null),
            new AccountDef("5400", "Food and catering", AccountType.EXPENSE, false, null),
            new AccountDef("5500", "Transport and fuel", AccountType.EXPENSE, false, null),
            new AccountDef("5600", "Administration and office", AccountType.EXPENSE, false, null),
            new AccountDef("5700", "Examination expenses", AccountType.EXPENSE, false, null),
            new AccountDef(OTHER_EXPENSES, "Other expenses", AccountType.EXPENSE, true, null));

    public static final List<CategoryDef> INCOME_CATEGORIES = List.of(
            new CategoryDef("Donations and grants", "4100"),
            new CategoryDef("Sales of uniforms and books", "4300"),
            new CategoryDef("Other income", OTHER_INCOME));

    public static final List<CategoryDef> EXPENSE_CATEGORIES = List.of(
            new CategoryDef("Teaching and learning materials", "5100"),
            new CategoryDef("Utilities", "5200"),
            new CategoryDef("Repairs and maintenance", "5300"),
            new CategoryDef("Food and catering", "5400"),
            new CategoryDef("Transport and fuel", "5500"),
            new CategoryDef("Administration and office", "5600"),
            new CategoryDef("Examination expenses", "5700"),
            new CategoryDef("Other expenses", OTHER_EXPENSES));

    /** Liability account for a payroll deduction or employer contribution, by component code. */
    private static final Map<String, String> PAYROLL_LIABILITIES = Map.of(
            "PAYE", PAYE_PAYABLE,
            "NSSF", NSSF_PAYABLE,
            "NSSF_ER", NSSF_PAYABLE,
            "WCF", WCF_PAYABLE,
            "SDL", SDL_PAYABLE,
            "HESLB", HESLB_PAYABLE);

    public static String payrollLiability(String componentCode) {
        return componentCode == null ? OTHER_DEDUCTIONS_PAYABLE
                : PAYROLL_LIABILITIES.getOrDefault(componentCode.toUpperCase(), OTHER_DEDUCTIONS_PAYABLE);
    }

    public static String cashAccountCode(CashAccount account) {
        return switch (account) {
            case CASH -> CASH;
            case BANK -> BANK;
            case MOBILE -> MOBILE;
        };
    }

    /** Accounts whose balance is money the school holds (cash-flow report). */
    public static final List<String> CASH_ACCOUNTS = List.of(CASH, BANK, MOBILE);
}
