package com.schoolmanagement.finance.infrastructure.adapter;

import com.schoolmanagement.finance.application.port.BalanceReader;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.sql.Array;
import java.sql.Date;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Reads finance.v_invoice_balances, always restricted to the current school. */
@Component
class JdbcBalanceReader implements BalanceReader {

    private static final String SELECT = """
            select b.invoice_id, b.student_id, b.academic_year_id, b.term_id, i.invoice_number, i.invoice_date, b.due_date,
                   i.status, b.total_amount, b.paid_amount, b.balance
            from finance.v_invoice_balances b
            join finance.fee_invoices i on i.invoice_id = b.invoice_id
            where b.school_id = ?
            """;

    private static final RowMapper<InvoiceBalance> MAPPER = (rs, n) -> new InvoiceBalance(
            rs.getObject("invoice_id", UUID.class), rs.getObject("student_id", UUID.class),
            rs.getObject("academic_year_id", UUID.class), rs.getObject("term_id", UUID.class), rs.getString("invoice_number"),
            toLocal(rs.getDate("invoice_date")), toLocal(rs.getDate("due_date")), rs.getString("status"),
            rs.getBigDecimal("total_amount").setScale(2), rs.getBigDecimal("paid_amount").setScale(2),
            rs.getBigDecimal("balance").setScale(2));

    private final JdbcTemplate jdbc;

    JdbcBalanceReader(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<InvoiceBalance> ofStudents(Collection<UUID> studentIds) {
        if (studentIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query(con -> {
            var ps = con.prepareStatement(SELECT + " and b.student_id = any(?) order by i.invoice_date, i.invoice_number");
            ps.setObject(1, TenantContext.requireSchoolId());
            Array array = con.createArrayOf("uuid", studentIds.toArray());
            ps.setArray(2, array);
            return ps;
        }, MAPPER);
    }

    @Override
    public List<InvoiceBalance> ofInvoices(Collection<UUID> invoiceIds) {
        if (invoiceIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query(con -> {
            var ps = con.prepareStatement(SELECT + " and b.invoice_id = any(?)");
            ps.setObject(1, TenantContext.requireSchoolId());
            ps.setArray(2, con.createArrayOf("uuid", invoiceIds.toArray()));
            return ps;
        }, MAPPER);
    }

    @Override
    public List<InvoiceBalance> outstanding() {
        return jdbc.query(SELECT + " and b.balance > 0 order by i.invoice_date", MAPPER, TenantContext.requireSchoolId());
    }

    private static java.time.LocalDate toLocal(Date date) {
        return date == null ? null : date.toLocalDate();
    }
}
