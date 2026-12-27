package com.schoolmanagement.accounting.application.usecase;

import com.schoolmanagement.accounting.domain.model.AccountType;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Read queries over the ledger of the current school. Posted and reversed journals both count (a reversed journal and
 * its reversal cancel each other out); drafts never do.
 */
@Component
public class LedgerReader {

    public static final LocalDate BEGINNING = LocalDate.of(1900, 1, 1);
    public static final LocalDate END = LocalDate.of(9999, 12, 31);

    private final JdbcTemplate jdbc;

    LedgerReader(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record AccountTotal(UUID accountId, String code, String name, AccountType type, BigDecimal debit, BigDecimal credit) {

        /** Balance in the account's normal direction. */
        public BigDecimal balance(AccountType asType) {
            return asType.debitNormal() ? debit.subtract(credit) : credit.subtract(debit);
        }

        public BigDecimal balance() {
            return balance(type);
        }
    }

    /** Every account of the school with its debits and credits between the dates (inclusive; from null = all time). */
    public List<AccountTotal> accountTotals(LocalDate from, LocalDate to) {
        UUID school = TenantContext.requireSchoolId();
        return jdbc.query("""
                select a.account_id, a.account_code, a.account_name, a.account_type,
                       coalesce(t.debit, 0) as debit, coalesce(t.credit, 0) as credit
                from accounting.chart_of_accounts a
                left join (select l.account_id, sum(l.debit_amount) as debit, sum(l.credit_amount) as credit
                           from accounting.journal_entry_lines l
                           join accounting.journal_entries j on j.journal_id = l.journal_id
                           where j.school_id = ? and j.status <> 'DRAFT' and j.transaction_date between ? and ?
                           group by l.account_id) t on t.account_id = a.account_id
                where a.school_id = ?
                order by a.account_code
                """, (rs, n) -> new AccountTotal(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3),
                AccountType.valueOf(rs.getString(4)), rs.getBigDecimal(5), rs.getBigDecimal(6)),
                school, from == null ? BEGINNING : from, to, school);
    }

    /** Net movement of the given accounts per journal (cash-flow report), with the journal's source module. */
    public record CashMovement(UUID journalId, String sourceModule, BigDecimal amount) {
    }

    public List<CashMovement> cashMovements(Collection<String> accountCodes, LocalDate from, LocalDate to) {
        UUID school = TenantContext.requireSchoolId();
        String codes = String.join(",", accountCodes.stream().map(c -> "'" + c.replace("'", "") + "'").toList());
        return jdbc.query("""
                select j.journal_id, coalesce(j.source_module, 'MANUAL'), sum(l.debit_amount - l.credit_amount)
                from accounting.journal_entry_lines l
                join accounting.journal_entries j on j.journal_id = l.journal_id
                join accounting.chart_of_accounts a on a.account_id = l.account_id
                where j.school_id = ? and j.status <> 'DRAFT' and j.transaction_date between ? and ?
                  and a.account_code in (%s)
                group by j.journal_id, j.source_module
                having sum(l.debit_amount - l.credit_amount) <> 0
                """.formatted(codes), (rs, n) -> new CashMovement(rs.getObject(1, UUID.class), rs.getString(2),
                rs.getBigDecimal(3)), school, from, to);
    }

    /** Income (credit − debit) per income account and month. */
    public record MonthlyAmount(UUID accountId, String code, String name, LocalDate month, BigDecimal amount) {
    }

    public List<MonthlyAmount> monthly(AccountType type, LocalDate from, LocalDate to) {
        UUID school = TenantContext.requireSchoolId();
        String sign = type.debitNormal() ? "l.debit_amount - l.credit_amount" : "l.credit_amount - l.debit_amount";
        return jdbc.query("""
                select a.account_id, a.account_code, a.account_name, cast(date_trunc('month', j.transaction_date) as date),
                       sum(%s)
                from accounting.journal_entry_lines l
                join accounting.journal_entries j on j.journal_id = l.journal_id
                join accounting.chart_of_accounts a on a.account_id = l.account_id
                where j.school_id = ? and j.status <> 'DRAFT' and j.transaction_date between ? and ? and a.account_type = ?
                group by a.account_id, a.account_code, a.account_name, 4
                order by a.account_code, 4
                """.formatted(sign), (rs, n) -> new MonthlyAmount(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3),
                rs.getObject(4, LocalDate.class), rs.getBigDecimal(5)), school, from, to, type.name());
    }
}
