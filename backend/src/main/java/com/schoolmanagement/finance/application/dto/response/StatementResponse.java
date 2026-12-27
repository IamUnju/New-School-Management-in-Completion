package com.schoolmanagement.finance.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A student's fee statement. {@code balance} is what is still owed on invoices; {@code credit} is money received
 * but not yet used by an invoice. Entries run oldest first with a running balance (billed − received).
 */
public record StatementResponse(UUID studentId, String studentName, String admissionNumber, String controlNumber,
                                String currencyCode, BigDecimal totalBilled, BigDecimal totalPaid, BigDecimal balance,
                                BigDecimal credit, List<Entry> entries, List<InvoiceResponse> invoices,
                                List<PaymentResponse> payments) {

    /** @param type INVOICE, PAYMENT or REVERSAL */
    public record Entry(LocalDate date, String type, UUID sourceId, String reference, String description,
                        BigDecimal debit, BigDecimal credit, BigDecimal runningBalance) {
    }
}
