package com.schoolmanagement.finance.application;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.finance.FinanceApi;
import com.schoolmanagement.finance.application.port.BalanceReader;
import com.schoolmanagement.finance.domain.model.Payment;
import com.schoolmanagement.finance.domain.repository.FeeInvoiceRepository;
import com.schoolmanagement.finance.domain.repository.PaymentRepository;
import com.schoolmanagement.finance.domain.repository.StudentFeeAccountRepository;
import com.schoolmanagement.shared.domain.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Fee status for other modules. An invoice belongs to the requested term when it is for that term, or it is the
 * year's annual invoice (no term); invoices of terms or years that started earlier make up the arrears.
 */
@Service
@Transactional(readOnly = true)
class FinanceApiImpl implements FinanceApi {

    private final BalanceReader balances;
    private final StudentFeeAccountRepository accounts;
    private final FeeInvoiceRepository invoices;
    private final PaymentRepository payments;
    private final CoreApi core;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    FinanceApiImpl(BalanceReader balances, StudentFeeAccountRepository accounts, FeeInvoiceRepository invoices,
                   PaymentRepository payments, CoreApi core, org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.balances = balances;
        this.accounts = accounts;
        this.invoices = invoices;
        this.payments = payments;
        this.core = core;
    }

    @Override
    public FeeStatus getFeeStatus(UUID studentId, UUID academicYearId, UUID termId) {
        return getFeeStatuses(List.of(studentId), academicYearId, termId).get(studentId);
    }

    @Override
    public Map<UUID, FeeStatus> getFeeStatuses(Collection<UUID> studentIds, UUID academicYearId, UUID termId) {
        Map<UUID, FeeStatus> result = new HashMap<>();
        if (studentIds.isEmpty()) {
            return result;
        }
        LocalDate targetStart = core.findTerm(termId).map(CoreApi.TermSummary::startDate)
                .or(() -> core.findAcademicYear(academicYearId).map(CoreApi.AcademicYearSummary::startDate))
                .orElse(LocalDate.MIN);
        Map<UUID, LocalDate> starts = new HashMap<>();
        Map<UUID, List<BalanceReader.InvoiceBalance>> byStudent = balances.ofStudents(studentIds).stream()
                .collect(Collectors.groupingBy(BalanceReader.InvoiceBalance::studentId));
        for (UUID studentId : studentIds) {
            BigDecimal billed = Money.ZERO, paid = Money.ZERO, arrears = Money.ZERO;
            for (BalanceReader.InvoiceBalance invoice : byStudent.getOrDefault(studentId, List.of())) {
                boolean current = academicYearId.equals(invoice.academicYearId())
                        && (invoice.termId() == null || invoice.termId().equals(termId));
                if (current) {
                    billed = Money.add(billed, invoice.total());
                    paid = Money.add(paid, invoice.paid());
                } else if (startOf(invoice, starts).isBefore(targetStart) && invoice.balance().signum() > 0) {
                    arrears = Money.add(arrears, invoice.balance());
                }
            }
            result.put(studentId, new FeeStatus(studentId, billed, paid, Money.subtract(billed, paid), arrears,
                    Money.percentage(paid, billed, true), Money.percentage(paid, Money.add(billed, arrears), true)));
        }
        return result;
    }

    private LocalDate startOf(BalanceReader.InvoiceBalance invoice, Map<UUID, LocalDate> cache) {
        UUID key = invoice.termId() != null ? invoice.termId() : invoice.academicYearId();
        return cache.computeIfAbsent(key, k -> invoice.termId() != null
                ? core.findTerm(k).map(CoreApi.TermSummary::startDate).orElse(invoice.invoiceDate())
                : core.findAcademicYear(k).map(CoreApi.AcademicYearSummary::startDate).orElse(invoice.invoiceDate()));
    }

    @Override
    public Optional<AccountSummary> findAccount(UUID studentId) {
        return accounts.findByStudentId(studentId).map(account -> {
            List<BalanceReader.InvoiceBalance> rows = balances.ofStudents(List.of(studentId));
            BigDecimal billed = Money.sum(rows.stream().map(BalanceReader.InvoiceBalance::total).toList());
            BigDecimal paid = Money.sum(rows.stream().map(BalanceReader.InvoiceBalance::paid).toList());
            return new AccountSummary(studentId, account.getControlNumber(), account.getCurrencyCode(), billed, paid,
                    Money.subtract(billed, paid));
        });
    }

    @Override
    public Optional<InvoiceSummary> findInvoice(UUID invoiceId) {
        return invoices.findById(invoiceId).map(i -> {
            BigDecimal balance = balances.ofInvoices(List.of(invoiceId)).stream().findFirst()
                    .map(BalanceReader.InvoiceBalance::balance).orElse(Money.ZERO);
            return new InvoiceSummary(i.getId(), i.getStudentId(), i.getInvoiceNumber(), i.getTotalAmount(), balance,
                    i.getDueDate(), i.getStatus().name());
        });
    }

    @Override
    public Optional<PaymentSummary> findPayment(UUID paymentId) {
        return payments.findDetailed(paymentId).map((Payment p) -> new PaymentSummary(p.getId(), p.getStudentId(), p.getAmount(),
                p.receipt().map(r -> r.getReceiptNumber()).filter(Objects::nonNull).orElse(null), p.getMethod().getName(),
                p.getStatus().name(), p.getMethod().getCode(), p.getPaymentDate()));
    }

    @Override
    public List<DueInvoice> invoicesWithBalanceDueBetween(LocalDate from, LocalDate to) {
        return jdbc.query("""
                select b.invoice_id, b.student_id, i.invoice_number, b.due_date, b.balance
                from finance.v_invoice_balances b
                join finance.fee_invoices i on i.invoice_id = b.invoice_id
                where i.school_id = ? and b.balance > 0 and b.due_date between ? and ?
                order by b.due_date, i.invoice_number
                """, (rs, n) -> new DueInvoice(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3),
                rs.getObject(4, LocalDate.class), rs.getBigDecimal(5)),
                com.schoolmanagement.shared.security.tenant.TenantContext.requireSchoolId(), from, to);
    }
}
