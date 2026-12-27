package com.schoolmanagement.finance.domain.service;

import com.schoolmanagement.shared.domain.Money;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Splits an amount over open invoices: the oldest unpaid invoice first (invoice date, then due date, then number),
 * then the next, until the money runs out. What is left over stays on the payment as credit.
 */
public final class PaymentAllocator {

    private PaymentAllocator() {
    }

    public record OpenInvoice(UUID invoiceId, LocalDate invoiceDate, LocalDate dueDate, String invoiceNumber,
                              BigDecimal balance) {
    }

    public record Allocation(UUID invoiceId, BigDecimal amount) {
    }

    public record Plan(List<Allocation> allocations, BigDecimal remainder) {
    }

    static final Comparator<OpenInvoice> OLDEST_FIRST = Comparator
            .comparing(OpenInvoice::invoiceDate)
            .thenComparing(OpenInvoice::dueDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(OpenInvoice::invoiceNumber);

    public static Plan allocate(BigDecimal amount, Collection<OpenInvoice> invoices) {
        BigDecimal left = Money.normalize(amount);
        List<Allocation> allocations = new ArrayList<>();
        for (OpenInvoice invoice : invoices.stream().sorted(OLDEST_FIRST).toList()) {
            if (left.signum() <= 0) {
                break;
            }
            BigDecimal balance = Money.normalize(invoice.balance());
            if (balance.signum() <= 0) {
                continue;
            }
            BigDecimal take = Money.min(balance, left);
            allocations.add(new Allocation(invoice.invoiceId(), take));
            left = Money.subtract(left, take);
        }
        return new Plan(allocations, left);
    }
}
