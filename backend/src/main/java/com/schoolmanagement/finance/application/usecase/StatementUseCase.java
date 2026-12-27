package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.finance.application.dto.response.InvoiceResponse;
import com.schoolmanagement.finance.application.dto.response.PaymentResponse;
import com.schoolmanagement.finance.application.dto.response.StatementResponse;
import com.schoolmanagement.finance.domain.model.StudentFeeAccount;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** The fee statement of one student. */
@Service
public class StatementUseCase {

    private static final ZoneId ZONE = ZoneId.of("Africa/Dar_es_Salaam");

    private final FeeAccounts accounts;
    private final InvoiceQueriesUseCase invoices;
    private final PaymentQueriesUseCase payments;
    private final StudentsApi students;

    public StatementUseCase(FeeAccounts accounts, InvoiceQueriesUseCase invoices, PaymentQueriesUseCase payments,
                            StudentsApi students) {
        this.accounts = accounts;
        this.invoices = invoices;
        this.payments = payments;
        this.students = students;
    }

    @Transactional
    public StatementResponse statement(UUID studentId) {
        StudentsApi.StudentSummary student = students.findStudent(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student", studentId));
        StudentFeeAccount account = accounts.ensure(studentId);
        List<InvoiceResponse> invoiceList = invoices.ofStudent(studentId);
        List<PaymentResponse> paymentList = payments.ofStudent(studentId);

        record Raw(StatementResponse.Entry entry, int order) {
        }
        List<Raw> raw = new ArrayList<>();
        BigDecimal billed = Money.ZERO;
        BigDecimal balance = Money.ZERO;
        for (InvoiceResponse i : invoiceList) {
            if ("CANCELLED".equals(i.status())) {
                continue;
            }
            billed = Money.add(billed, i.totalAmount());
            balance = Money.add(balance, i.balance());
            raw.add(new Raw(new StatementResponse.Entry(i.invoiceDate(), "INVOICE", i.id(), i.invoiceNumber(),
                    i.termName() == null ? "Annual fees" : i.termName(), i.totalAmount(), Money.ZERO, null), 0));
        }
        BigDecimal credit = Money.ZERO;
        for (PaymentResponse p : paymentList) {
            String description = p.methodName() + " · " + p.reference();
            raw.add(new Raw(new StatementResponse.Entry(p.paymentDate().atZoneSameInstant(ZONE).toLocalDate(), "PAYMENT", p.id(),
                    p.receiptNumber() == null ? p.reference() : p.receiptNumber(), description, Money.ZERO, p.amount(), null), 1));
            if (p.reversal() != null) {
                raw.add(new Raw(new StatementResponse.Entry(p.reversal().reversedAt().atZoneSameInstant(ZONE).toLocalDate(),
                        "REVERSAL", p.id(), p.reversal().reference(), p.reversal().reason(), p.amount(), Money.ZERO, null), 2));
            }
            if ("CONFIRMED".equals(p.status())) {
                credit = Money.add(credit, p.unallocatedAmount());
            }
        }
        raw.sort(Comparator.comparing((Raw r) -> r.entry().date()).thenComparingInt(Raw::order));
        List<StatementResponse.Entry> entries = new ArrayList<>();
        BigDecimal running = Money.ZERO;
        for (Raw r : raw) {
            running = Money.subtract(Money.add(running, r.entry().debit()), r.entry().credit());
            StatementResponse.Entry e = r.entry();
            entries.add(new StatementResponse.Entry(e.date(), e.type(), e.sourceId(), e.reference(), e.description(),
                    e.debit(), e.credit(), running));
        }
        return new StatementResponse(studentId, student.fullName(), student.admissionNumber(), account.getControlNumber(),
                account.getCurrencyCode(), billed, Money.subtract(billed, balance), balance, credit, entries, invoiceList,
                paymentList);
    }
}
