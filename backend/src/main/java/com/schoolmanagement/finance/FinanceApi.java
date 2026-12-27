package com.schoolmanagement.finance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Public API of the finance module. All methods work on the current school (TenantContext). */
public interface FinanceApi {

    /**
     * Fee position of a student for a term. {@code billed}/{@code paid} cover the term's invoices (and the year's
     * annual invoice); {@code arrears} is what is still owed on invoices of earlier terms and years.
     */
    FeeStatus getFeeStatus(UUID studentId, UUID academicYearId, UUID termId);

    /** {@link #getFeeStatus} for many students in one go (examination eligibility, reports). */
    Map<UUID, FeeStatus> getFeeStatuses(Collection<UUID> studentIds, UUID academicYearId, UUID termId);

    Optional<AccountSummary> findAccount(UUID studentId);

    Optional<InvoiceSummary> findInvoice(UUID invoiceId);

    Optional<PaymentSummary> findPayment(UUID paymentId);

    /** Open invoices (balance above zero) whose due date lies between the two dates, inclusive (fee reminders). */
    java.util.List<DueInvoice> invoicesWithBalanceDueBetween(LocalDate from, LocalDate to);

    /**
     * @param percentPaid              paid / billed for the term (100 when nothing is billed)
     * @param percentPaidWithArrears   paid / (billed + arrears)
     */
    record FeeStatus(UUID studentId, BigDecimal billed, BigDecimal paid, BigDecimal balance, BigDecimal arrears,
                     BigDecimal percentPaid, BigDecimal percentPaidWithArrears) {

        public BigDecimal percentPaid(boolean includeArrears) {
            return includeArrears ? percentPaidWithArrears : percentPaid;
        }
    }

    record AccountSummary(UUID studentId, String controlNumber, String currencyCode, BigDecimal totalBilled,
                          BigDecimal totalPaid, BigDecimal totalBalance) {
    }

    record InvoiceSummary(UUID id, UUID studentId, String invoiceNumber, BigDecimal totalAmount, BigDecimal balance,
                          LocalDate dueDate, String status) {
    }

    /** @param methodCode CASH, BANK, MPESA, MIXX, AIRTEL, HALOPESA, GEPG ... (accounting picks the cash account from it) */
    record PaymentSummary(UUID id, UUID studentId, BigDecimal amount, String receiptNumber, String methodName,
                          String status, String methodCode, java.time.OffsetDateTime paymentDate) {
    }

    record DueInvoice(UUID invoiceId, UUID studentId, String invoiceNumber, LocalDate dueDate, BigDecimal balance) {
    }
}
