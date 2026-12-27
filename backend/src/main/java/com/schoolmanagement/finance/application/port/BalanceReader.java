package com.schoolmanagement.finance.application.port;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Reads the derived balances (finance.v_invoice_balances) of the current school. Balances are never stored. */
public interface BalanceReader {

    record InvoiceBalance(UUID invoiceId, UUID studentId, UUID academicYearId, UUID termId, String invoiceNumber,
                          LocalDate invoiceDate, LocalDate dueDate, String status, BigDecimal total, BigDecimal paid,
                          BigDecimal balance) {
    }

    List<InvoiceBalance> ofStudents(Collection<UUID> studentIds);

    List<InvoiceBalance> ofInvoices(Collection<UUID> invoiceIds);

    /** Every invoice of the school with something still to pay. */
    List<InvoiceBalance> outstanding();
}
