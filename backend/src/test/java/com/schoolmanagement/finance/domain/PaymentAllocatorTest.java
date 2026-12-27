package com.schoolmanagement.finance.domain;

import com.schoolmanagement.finance.domain.service.PaymentAllocator;
import com.schoolmanagement.finance.domain.service.PaymentAllocator.OpenInvoice;
import com.schoolmanagement.shared.domain.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentAllocatorTest {

    private final OpenInvoice older = new OpenInvoice(UUID.randomUUID(), LocalDate.of(2026, 7, 7), LocalDate.of(2026, 8, 1), "INV-2", Money.of(100_000));
    private final OpenInvoice current = new OpenInvoice(UUID.randomUUID(), LocalDate.of(2027, 1, 8), LocalDate.of(2027, 2, 1), "INV-9", Money.of(500_000));

    @Test
    void oldestInvoiceIsPaidFirst() {
        var plan = PaymentAllocator.allocate(Money.of(150_000), List.of(current, older));
        assertThat(plan.allocations()).containsExactly(
                new PaymentAllocator.Allocation(older.invoiceId(), Money.of(100_000)),
                new PaymentAllocator.Allocation(current.invoiceId(), Money.of(50_000)));
        assertThat(plan.remainder()).isEqualByComparingTo("0");
    }

    @Test
    void oneSmallPaymentTouchesOnlyTheOldestInvoice() {
        var plan = PaymentAllocator.allocate(Money.of(40_000), List.of(current, older));
        assertThat(plan.allocations()).containsExactly(new PaymentAllocator.Allocation(older.invoiceId(), Money.of(40_000)));
    }

    @Test
    void overpaymentStaysAsCredit() {
        var plan = PaymentAllocator.allocate(Money.of(700_000), List.of(current, older));
        assertThat(plan.allocations()).hasSize(2);
        assertThat(plan.remainder()).isEqualByComparingTo("100000");
    }

    @Test
    void settledInvoicesAreSkippedAndSameDayInvoicesGoByDueDateThenNumber() {
        OpenInvoice paid = new OpenInvoice(UUID.randomUUID(), LocalDate.of(2026, 1, 1), null, "INV-1", Money.ZERO);
        OpenInvoice a = new OpenInvoice(UUID.randomUUID(), LocalDate.of(2027, 1, 8), LocalDate.of(2027, 3, 1), "INV-3", Money.of(10));
        OpenInvoice b = new OpenInvoice(UUID.randomUUID(), LocalDate.of(2027, 1, 8), LocalDate.of(2027, 2, 1), "INV-4", Money.of(10));
        var plan = PaymentAllocator.allocate(Money.of(15), List.of(a, paid, b));
        assertThat(plan.allocations()).extracting(PaymentAllocator.Allocation::invoiceId).containsExactly(b.invoiceId(), a.invoiceId());
    }

    @Test
    void noOpenInvoicesMeansEverythingIsCredit() {
        var plan = PaymentAllocator.allocate(Money.of(5_000), List.of());
        assertThat(plan.allocations()).isEmpty();
        assertThat(plan.remainder()).isEqualByComparingTo("5000");
    }
}
