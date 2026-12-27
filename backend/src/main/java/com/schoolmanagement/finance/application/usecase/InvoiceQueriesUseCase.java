package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.finance.application.dto.response.InvoiceResponse;
import com.schoolmanagement.finance.domain.model.FeeInvoice;
import com.schoolmanagement.finance.domain.model.InvoiceStatus;
import com.schoolmanagement.finance.domain.repository.FeeInvoiceRepository;
import com.schoolmanagement.finance.domain.repository.PaymentAllocationRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Invoice lists and details (with derived paid amount and balance), and cancellation of unpaid invoices. */
@Service
public class InvoiceQueriesUseCase {

    private static final Set<String> SORTABLE = Set.of("invoiceDate", "invoiceNumber", "dueDate", "totalAmount", "status");
    private static final UUID NONE = new UUID(0, 0);

    private final FeeInvoiceRepository invoices;
    private final PaymentAllocationRepository allocations;
    private final StudentsApi students;
    private final CoreApi core;
    private final AuditApi audit;

    public InvoiceQueriesUseCase(FeeInvoiceRepository invoices, PaymentAllocationRepository allocations,
                                 StudentsApi students, CoreApi core, AuditApi audit) {
        this.invoices = invoices;
        this.allocations = allocations;
        this.students = students;
        this.core = core;
        this.audit = audit;
    }

    public record Filter(UUID academicYearId, UUID termId, InvoiceStatus status, UUID studentId, UUID classId, String query) {
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceResponse> search(Filter filter, Pageable pageable) {
        List<UUID> studentIds = null;
        if (filter.studentId() != null) {
            studentIds = List.of(filter.studentId());
        } else if (filter.classId() != null) {
            studentIds = students.activeEnrollmentsOfClass(filter.classId()).stream().map(StudentsApi.EnrollmentSummary::studentId).toList();
        }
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
        Page<FeeInvoice> page = invoices.search(filter.academicYearId(), filter.termId(), filter.status(), noStudentFilter,
                noStudentFilter || studentIds.isEmpty() ? List.of(NONE) : studentIds, like,
                PageRequests.of(pageable, SORTABLE, Sort.by(Sort.Direction.DESC, "invoiceDate").and(Sort.by("invoiceNumber"))));
        Map<UUID, StudentsApi.StudentSummary> names = studentsOf(page.getContent().stream().map(FeeInvoice::getStudentId).toList());
        Map<UUID, BigDecimal> paid = paid(page.getContent().stream().map(FeeInvoice::getId).toList());
        Map<UUID, String> terms = new HashMap<>();
        return PageResponse.from(page, invoice -> toResponse(invoice, names.get(invoice.getStudentId()),
                paid.getOrDefault(invoice.getId(), Money.ZERO), termName(invoice.getTermId(), terms), false));
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(UUID id) {
        FeeInvoice invoice = invoices.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Invoice", id));
        return toResponse(invoice, students.findStudent(invoice.getStudentId()).orElse(null),
                paid(List.of(id)).getOrDefault(id, Money.ZERO), termName(invoice.getTermId(), new HashMap<>()), true);
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> ofStudent(UUID studentId) {
        List<FeeInvoice> list = invoices.findByStudent(studentId);
        StudentsApi.StudentSummary student = students.findStudent(studentId).orElse(null);
        Map<UUID, BigDecimal> paid = paid(list.stream().map(FeeInvoice::getId).toList());
        Map<UUID, String> terms = new HashMap<>();
        return list.stream().map(i -> toResponse(i, student, paid.getOrDefault(i.getId(), Money.ZERO),
                termName(i.getTermId(), terms), true)).toList();
    }

    /** Cancels an invoice that has no confirmed payment on it (e.g. issued by mistake). Audited with the reason. */
    @Transactional
    public InvoiceResponse cancel(UUID id, String reason) {
        FeeInvoice invoice = invoices.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Invoice", id));
        if (allocations.invoiceHasConfirmedAllocations(id)) {
            throw new BusinessRuleViolationException("INVOICE_HAS_PAYMENTS",
                    "Payments are allocated to this invoice. Reverse them before cancelling it.");
        }
        invoice.cancel();
        audit.record(new AuditActivity(TenantContext.requireSchoolId(), CurrentUser.findUserId().orElse(null),
                AuditAction.UPDATE, "finance", "FeeInvoice", id, Map.of("status", "ISSUED"),
                Map.of("status", "CANCELLED", "reason", reason)));
        return get(id);
    }

    Map<UUID, BigDecimal> paid(Collection<UUID> invoiceIds) {
        if (invoiceIds.isEmpty()) {
            return Map.of();
        }
        return allocations.confirmedPaidByInvoice(invoiceIds).stream()
                .collect(Collectors.toMap(PaymentAllocationRepository.InvoicePaid::getInvoiceId, r -> Money.normalize(r.getPaid())));
    }

    private Map<UUID, StudentsApi.StudentSummary> studentsOf(Collection<UUID> ids) {
        return students.findStudents(ids.stream().distinct().toList()).stream()
                .collect(Collectors.toMap(StudentsApi.StudentSummary::id, Function.identity()));
    }

    private String termName(UUID termId, Map<UUID, String> cache) {
        if (termId == null) {
            return null;
        }
        return cache.computeIfAbsent(termId, id -> core.findTerm(id)
                .map(t -> t.name() + " " + t.academicYearName()).orElse(null));
    }

    static InvoiceResponse toResponse(FeeInvoice i, StudentsApi.StudentSummary student, BigDecimal paid, String termName,
                                      boolean withItems) {
        BigDecimal balance = i.getStatus() == InvoiceStatus.CANCELLED ? Money.ZERO : Money.subtract(i.getTotalAmount(), paid);
        return new InvoiceResponse(i.getId(), i.getInvoiceNumber(), i.getStudentId(),
                student == null ? null : student.fullName(), student == null ? null : student.admissionNumber(),
                i.getAcademicYearId(), i.getTermId(), termName, i.getInvoiceDate(), i.getDueDate(), i.getTotalAmount(),
                i.discountTotal(), paid, balance, i.getStatus().name(),
                withItems ? i.getItems().stream().map(item -> new InvoiceResponse.Item(item.getId(), item.getCategory().getName(),
                        item.getDescription(), item.getUnitAmount(), item.getDiscountAmount(), item.getTotalAmount())).toList() : null);
    }
}
