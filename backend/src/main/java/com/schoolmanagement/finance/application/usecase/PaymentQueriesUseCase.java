package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.finance.application.dto.response.PaymentMethodResponse;
import com.schoolmanagement.finance.application.dto.response.PaymentResponse;
import com.schoolmanagement.finance.application.port.BalanceReader;
import com.schoolmanagement.finance.application.port.ReceiptPdfPort;
import com.schoolmanagement.finance.domain.model.Payment;
import com.schoolmanagement.finance.domain.model.PaymentStatus;
import com.schoolmanagement.finance.domain.model.ReversalRequestStatus;
import com.schoolmanagement.finance.domain.repository.PaymentMethodRepository;
import com.schoolmanagement.finance.domain.repository.PaymentRepository;
import com.schoolmanagement.finance.domain.repository.PaymentReversalRequestRepository;
import com.schoolmanagement.finance.domain.repository.StudentFeeAccountRepository;
import com.schoolmanagement.identity.IdentityApi;
import com.schoolmanagement.identity.UserAccountSummary;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Payment lists, details, methods and receipt PDFs. */
@Service
public class PaymentQueriesUseCase {

    private static final Set<String> SORTABLE = Set.of("paymentDate", "amount", "reference", "status");
    private static final UUID NONE = new UUID(0, 0);
    private static final OffsetDateTime EARLIEST = OffsetDateTime.parse("2000-01-01T00:00:00Z");
    private static final OffsetDateTime LATEST = OffsetDateTime.parse("2999-01-01T00:00:00Z");
    private static final ZoneId ZONE = ZoneId.of("Africa/Dar_es_Salaam");

    private final PaymentRepository payments;
    private final PaymentMethodRepository methods;
    private final PaymentReversalRequestRepository reversalRequests;
    private final StudentFeeAccountRepository accounts;
    private final BalanceReader balances;
    private final ReceiptPdfPort pdf;
    private final StudentsApi students;
    private final CoreApi core;
    private final IdentityApi identity;

    public PaymentQueriesUseCase(PaymentRepository payments, PaymentMethodRepository methods,
                                 PaymentReversalRequestRepository reversalRequests, StudentFeeAccountRepository accounts,
                                 BalanceReader balances, ReceiptPdfPort pdf, StudentsApi students, CoreApi core,
                                 IdentityApi identity) {
        this.payments = payments;
        this.methods = methods;
        this.reversalRequests = reversalRequests;
        this.accounts = accounts;
        this.balances = balances;
        this.pdf = pdf;
        this.students = students;
        this.core = core;
        this.identity = identity;
    }

    public record Filter(PaymentStatus status, UUID methodId, LocalDate from, LocalDate to, UUID studentId, String query) {
    }

    @Transactional(readOnly = true)
    public List<PaymentMethodResponse> methods() {
        return methods.findByActiveTrueOrderByNameAsc().stream()
                .map(m -> new PaymentMethodResponse(m.getId(), m.getCode(), m.getName(), m.isManualEntry(),
                        "AGGREGATOR".equals(m.getProvider())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentResponse> search(Filter filter, Pageable pageable) {
        List<UUID> studentIds = filter.studentId() == null ? null : List.of(filter.studentId());
        String like = "";
        if (filter.query() != null && !filter.query().isBlank()) {
            List<UUID> matches = students.searchStudents(filter.query(), 200).stream().map(StudentsApi.StudentSummary::id).toList();
            if (!matches.isEmpty() && studentIds == null) {
                studentIds = matches;
            } else {
                like = "%" + filter.query().trim().toLowerCase(Locale.ROOT) + "%";
            }
        }
        boolean noStudentFilter = studentIds == null;
        OffsetDateTime from = filter.from() == null ? EARLIEST : filter.from().atStartOfDay(ZONE).toOffsetDateTime();
        OffsetDateTime to = filter.to() == null ? LATEST : filter.to().plusDays(1).atStartOfDay(ZONE).toOffsetDateTime();
        Page<Payment> page = payments.search(filter.status(), filter.methodId(), from, to, noStudentFilter,
                noStudentFilter || studentIds.isEmpty() ? List.of(NONE) : studentIds, like,
                PageRequests.of(pageable, SORTABLE, Sort.by(Sort.Direction.DESC, "paymentDate")));
        Map<UUID, StudentsApi.StudentSummary> names = students.findStudents(page.getContent().stream()
                .map(Payment::getStudentId).distinct().toList()).stream()
                .collect(Collectors.toMap(StudentsApi.StudentSummary::id, Function.identity()));
        return PageResponse.from(page, p -> {
            StudentsApi.StudentSummary s = names.get(p.getStudentId());
            return PaymentResponse.from(p, s == null ? null : s.fullName(), s == null ? null : s.admissionNumber(), false,
                    false);
        });
    }

    @Transactional(readOnly = true)
    public PaymentResponse get(UUID id) {
        Payment p = require(id);
        StudentsApi.StudentSummary s = students.findStudent(p.getStudentId()).orElse(null);
        return PaymentResponse.from(p, s == null ? null : s.fullName(), s == null ? null : s.admissionNumber(), true,
                reversalRequests.existsByPaymentIdAndStatus(id, ReversalRequestStatus.PENDING));
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> ofStudent(UUID studentId) {
        StudentsApi.StudentSummary s = students.findStudent(studentId).orElse(null);
        List<Payment> list = payments.findByStudent(studentId);
        java.util.Set<UUID> pending = list.isEmpty() ? java.util.Set.of()
                : reversalRequests.findPaymentIdsWithStatus(list.stream().map(Payment::getId).toList(), ReversalRequestStatus.PENDING);
        return list.stream()
                .map(p -> PaymentResponse.from(p, s == null ? null : s.fullName(), s == null ? null : s.admissionNumber(),
                        true, pending.contains(p.getId())))
                .toList();
    }

    public record ReceiptFile(String fileName, byte[] content) {
    }

    @Transactional(readOnly = true)
    public ReceiptFile receipt(UUID paymentId) {
        Payment p = require(paymentId);
        var receipt = p.receipt().orElseThrow(() -> new BusinessRuleViolationException("NO_RECEIPT", "This payment has no receipt."));
        StudentsApi.StudentSummary student = students.findStudent(p.getStudentId()).orElse(null);
        CoreApi.SchoolSummary school = core.findSchool(TenantContext.requireSchoolId()).orElseThrow();
        String className = core.currentAcademicYear()
                .flatMap(year -> students.findEnrollment(p.getStudentId(), year.id()))
                .flatMap(e -> core.findClass(e.classId())).map(CoreApi.ClassSummary::name).orElse(null);
        String controlNumber = accounts.findByStudentId(p.getStudentId()).map(a -> a.getControlNumber()).orElse(null);
        var balance = Money.sum(balances.ofStudents(List.of(p.getStudentId())).stream()
                .map(BalanceReader.InvoiceBalance::balance).toList());
        String receivedBy = p.getReceivedBy() == null ? null
                : identity.findUser(p.getReceivedBy()).map(UserAccountSummary::displayName).orElse(null);
        List<ReceiptPdfPort.Line> lines = p.getAllocations().stream()
                .map(a -> new ReceiptPdfPort.Line(a.getInvoice().getInvoiceNumber(), "Fees", a.getAmount())).toList();
        byte[] content = pdf.render(new ReceiptPdfPort.Receipt(school.name(), null, null, receipt.getReceiptNumber(),
                receipt.getIssuedAt(), student == null ? "" : student.fullName(),
                student == null ? "" : student.admissionNumber(), className, controlNumber, p.getMethod().getName(),
                p.getReference(), p.getPayerName(), p.getAmount(), school.currencyCode(), lines, p.unallocated(), balance,
                p.getStatus().name(), receivedBy));
        return new ReceiptFile(receipt.getReceiptNumber().replaceAll("[^A-Za-z0-9-]", "_") + ".pdf", content);
    }

    private Payment require(UUID id) {
        return payments.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Payment", id));
    }
}
