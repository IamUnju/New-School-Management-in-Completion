package com.schoolmanagement.communications.infrastructure.adapter;

import com.schoolmanagement.communications.CommunicationsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.ExaminationsApi;
import com.schoolmanagement.examinations.events.ExaminationNumberIssuedEvent;
import com.schoolmanagement.examinations.events.ResultsPublishedEvent;
import com.schoolmanagement.payroll.PayrollApi;
import com.schoolmanagement.payroll.events.PayrollPaidEvent;
import com.schoolmanagement.finance.FinanceApi;
import com.schoolmanagement.finance.events.InvoiceIssuedEvent;
import com.schoolmanagement.finance.events.PaymentConfirmedEvent;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Automatic SMS to the student's primary contact: invoice issued, payment received, examination number issued,
 * results published.
 * Queued in the outbox after the source transaction commits; idempotent on (type, source id).
 */
@Component
class NotificationEventListeners {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CommunicationsApi communications;
    private final StudentsApi students;
    private final FinanceApi finance;
    private final CoreApi core;
    private final ExaminationsApi examinations;
    private final PayrollApi payroll;

    NotificationEventListeners(CommunicationsApi communications, StudentsApi students, FinanceApi finance, CoreApi core,
                               ExaminationsApi examinations, PayrollApi payroll) {
        this.payroll = payroll;
        this.communications = communications;
        this.students = students;
        this.finance = finance;
        this.core = core;
        this.examinations = examinations;
    }

    @ApplicationModuleListener
    void on(InvoiceIssuedEvent event) {
        TenantContext.runAsSchool(event.schoolId(), () -> {
            Map<String, String> values = common(event.schoolId(), event.studentId());
            values.put("invoice_number", event.invoiceNumber());
            values.put("amount", money(event.totalAmount()));
            values.put("due_date", event.dueDate() == null ? "" : DATE.format(event.dueDate()));
            values.put("control_number", finance.findAccount(event.studentId()).map(FinanceApi.AccountSummary::controlNumber).orElse(""));
            queue("INVOICE_ISSUED", event.invoiceId(), event.studentId(), values);
        });
    }

    @ApplicationModuleListener
    void on(PaymentConfirmedEvent event) {
        TenantContext.runAsSchool(event.schoolId(), () -> {
            Map<String, String> values = common(event.schoolId(), event.studentId());
            values.put("amount", money(event.amount()));
            values.put("receipt_number", event.receiptNumber());
            values.put("balance", money(finance.findAccount(event.studentId()).map(FinanceApi.AccountSummary::totalBalance)
                    .orElse(BigDecimal.ZERO)));
            queue("PAYMENT_RECEIVED", event.paymentId(), event.studentId(), values);
        });
    }

    @ApplicationModuleListener
    void on(ExaminationNumberIssuedEvent event) {
        TenantContext.runAsSchool(event.schoolId(), () -> {
            Map<String, String> values = common(event.schoolId(), event.studentId());
            values.put("examination_number", event.examinationNumber());
            values.put("examination_name", event.examinationName());
            queue("EXAM_NUMBER_ISSUED", event.examinationNumberId(), event.studentId(), values);
        });
    }

    /** One SMS per published report card (source = report card, so a retried event never sends twice). */
    @ApplicationModuleListener
    void on(ResultsPublishedEvent event) {
        TenantContext.runAsSchool(event.schoolId(), () -> {
            for (ExaminationsApi.PublishedResult result : examinations.publishedReportCards(event.examinationId())) {
                Map<String, String> values = common(event.schoolId(), result.studentId());
                values.put("examination_name", event.examinationName());
                values.put("average", result.average() == null ? "-" : result.average().toPlainString());
                values.put("grade", result.grade() == null ? "-" : result.grade());
                values.put("division_text", result.division() == null ? "" : ", Div " + result.division());
                values.put("position", result.classPosition() == null ? "-"
                        : result.classPosition() + "/" + result.classSize());
                queue("RESULTS_PUBLISHED", result.reportCardId(), result.studentId(), values);
            }
        });
    }

    /** One SMS per employee paid (source = payroll record). */
    @ApplicationModuleListener
    void on(PayrollPaidEvent event) {
        TenantContext.runAsSchool(event.schoolId(), () -> {
            Map<String, String> school = new HashMap<>();
            core.findSchool(event.schoolId()).ifPresent(s -> {
                school.put("school_name", s.name());
                school.put("currency", s.currencyCode());
            });
            for (PayrollApi.PaidRecord record : payroll.paidRecords(event.runId())) {
                if (record.phone() == null) {
                    continue;
                }
                Map<String, String> values = new HashMap<>(school);
                values.put("employee_name", record.employeeName());
                values.put("period_name", record.periodName());
                values.put("net_amount", money(record.netSalary()));
                values.put("reference", record.reference());
                communications.queue(new CommunicationsApi.Message("PAYROLL_PAID", record.recordId(), "SMS", values,
                        List.of(new CommunicationsApi.Recipient(null, record.phone(), record.employeeName()))));
            }
        });
    }

    private void queue(String type, UUID sourceId, UUID studentId, Map<String, String> values) {
        Optional<StudentsApi.GuardianContact> contact = students.primaryContact(studentId);
        List<CommunicationsApi.Recipient> recipients = contact
                .map(c -> List.of(new CommunicationsApi.Recipient(c.userId(), c.phone(), c.fullName()))).orElse(List.of());
        communications.queue(new CommunicationsApi.Message(type, sourceId, "SMS", values, recipients));
    }

    private Map<String, String> common(UUID schoolId, UUID studentId) {
        Map<String, String> values = new HashMap<>();
        core.findSchool(schoolId).ifPresent(s -> {
            values.put("school_name", s.name());
            values.put("currency", s.currencyCode());
        });
        students.findStudent(studentId).ifPresent(s -> values.put("student_name", s.fullName()));
        return values;
    }

    static String money(BigDecimal value) {
        return new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value == null ? BigDecimal.ZERO : value);
    }
}
