package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.finance.domain.model.FeeInvoice;
import com.schoolmanagement.finance.domain.model.Payment;
import com.schoolmanagement.finance.domain.model.PaymentMethod;
import com.schoolmanagement.finance.domain.repository.FeeInvoiceRepository;
import com.schoolmanagement.finance.domain.repository.PaymentAllocationRepository;
import com.schoolmanagement.finance.domain.repository.PaymentRepository;
import com.schoolmanagement.finance.domain.service.PaymentAllocator;
import com.schoolmanagement.finance.events.PaymentConfirmedEvent;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.numbering.NumberSequenceService;
import com.schoolmanagement.shared.numbering.SequenceType;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Posts confirmed payments and allocates money to invoices, always while holding the student's fee account row
 * lock (SELECT ... FOR UPDATE), so two payments for the same student never allocate at the same time.
 */
@Service
public class PaymentPostingService {

    private final FeeAccounts accounts;
    private final PaymentRepository payments;
    private final FeeInvoiceRepository invoices;
    private final PaymentAllocationRepository allocations;
    private final NumberSequenceService numbers;
    private final CoreApi core;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public PaymentPostingService(FeeAccounts accounts, PaymentRepository payments, FeeInvoiceRepository invoices,
                                 PaymentAllocationRepository allocations, NumberSequenceService numbers, CoreApi core,
                                 ApplicationEventPublisher events, Clock clock) {
        this.accounts = accounts;
        this.payments = payments;
        this.invoices = invoices;
        this.allocations = allocations;
        this.numbers = numbers;
        this.core = core;
        this.events = events;
        this.clock = clock;
    }

    public record NewPayment(UUID studentId, BigDecimal amount, PaymentMethod method, String reference,
                             OffsetDateTime paymentDate, String payerPhone, String payerName, UUID receivedBy) {
    }

    /**
     * Records a confirmed payment, allocates it (oldest invoice first), issues its receipt and publishes
     * {@link PaymentConfirmedEvent}. Fails with DUPLICATE_PAYMENT if the method + reference was already recorded.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public Payment post(NewPayment command) {
        accounts.lock(command.studentId());
        if (payments.existsByMethodIdAndReference(command.method().getId(), command.reference().trim())) {
            throw new BusinessRuleViolationException("DUPLICATE_PAYMENT",
                    "A " + command.method().getName() + " payment with reference " + command.reference().trim() + " is already recorded.");
        }
        Payment payment = new Payment(command.studentId(), command.reference(), command.amount(),
                command.paymentDate() == null ? OffsetDateTime.now(clock) : command.paymentDate(), command.method(),
                command.payerPhone(), command.payerName(), command.receivedBy());
        payments.save(payment);
        allocateCredit(payment, invoices.findOpenOfStudent(command.studentId()));
        UUID schoolId = TenantContext.requireSchoolId();
        String code = core.findSchool(schoolId).orElseThrow().code().toUpperCase(Locale.ROOT);
        String year = Integer.toString(payment.getPaymentDate().atZoneSameInstant(clock.getZone()).getYear());
        payment.issueReceipt(numbers.nextFormatted(schoolId, SequenceType.RECEIPT, year, code + "-RCT-" + year + "-", 6),
                OffsetDateTime.now(clock));
        payments.flush();
        events.publishEvent(new PaymentConfirmedEvent(schoolId, payment.getId(), payment.getStudentId(), payment.getAmount(),
                payment.getReceipt().getReceiptNumber(), command.receivedBy() == null, clock.instant()));
        return payment;
    }

    /**
     * Uses the student's unallocated credit (overpayments, payments freed by a cancelled invoice) for open
     * invoices, oldest payment and oldest invoice first. Takes the account lock.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void applyCredit(UUID studentId) {
        accounts.lock(studentId);
        List<Payment> withCredit = payments.findConfirmedOfStudent(studentId).stream()
                .filter(p -> p.unallocated().signum() > 0).toList();
        if (withCredit.isEmpty()) {
            return;
        }
        List<FeeInvoice> open = invoices.findOpenOfStudent(studentId);
        for (Payment payment : withCredit) {
            allocateCredit(payment, open);
        }
    }

    /** Re-computes the status of each invoice from its confirmed allocations. */
    @Transactional(propagation = Propagation.REQUIRED)
    public void refreshStatuses(Collection<FeeInvoice> affected) {
        Map<UUID, BigDecimal> paid = paidByInvoice(affected.stream().map(FeeInvoice::getId).toList());
        affected.forEach(invoice -> invoice.refreshStatus(paid.getOrDefault(invoice.getId(), Money.ZERO)));
    }

    private void allocateCredit(Payment payment, List<FeeInvoice> open) {
        if (open.isEmpty() || payment.unallocated().signum() <= 0) {
            return;
        }
        payments.flush();
        Map<UUID, BigDecimal> paid = paidByInvoice(open.stream().map(FeeInvoice::getId).toList());
        Map<UUID, FeeInvoice> byId = new HashMap<>();
        List<PaymentAllocator.OpenInvoice> candidates = open.stream().map(invoice -> {
            byId.put(invoice.getId(), invoice);
            return new PaymentAllocator.OpenInvoice(invoice.getId(), invoice.getInvoiceDate(), invoice.getDueDate(),
                    invoice.getInvoiceNumber(), Money.subtract(invoice.getTotalAmount(), paid.getOrDefault(invoice.getId(), Money.ZERO)));
        }).toList();
        PaymentAllocator.Plan plan = PaymentAllocator.allocate(payment.unallocated(), candidates);
        for (PaymentAllocator.Allocation allocation : plan.allocations()) {
            FeeInvoice invoice = byId.get(allocation.invoiceId());
            payment.allocate(invoice, allocation.amount());
            invoice.refreshStatus(Money.add(paid.getOrDefault(invoice.getId(), Money.ZERO), allocation.amount()));
        }
        payments.flush();
    }

    private Map<UUID, BigDecimal> paidByInvoice(Collection<UUID> invoiceIds) {
        Map<UUID, BigDecimal> paid = new HashMap<>();
        if (invoiceIds.isEmpty()) {
            return paid;
        }
        for (PaymentAllocationRepository.InvoicePaid row : allocations.confirmedPaidByInvoice(invoiceIds)) {
            paid.put(row.getInvoiceId(), Money.normalize(row.getPaid()));
        }
        return paid;
    }
}
