package com.schoolmanagement.finance.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.finance.application.FinanceProperties;
import com.schoolmanagement.finance.application.dto.request.GenerateInvoicesRequest;
import com.schoolmanagement.finance.application.dto.response.InvoiceGenerationResponse;
import com.schoolmanagement.finance.domain.model.FeeCategory;
import com.schoolmanagement.finance.domain.model.FeeDiscount;
import com.schoolmanagement.finance.domain.model.FeeInvoice;
import com.schoolmanagement.finance.domain.model.FeeStructure;
import com.schoolmanagement.finance.domain.model.FeeStructureItem;
import com.schoolmanagement.finance.domain.model.InvoiceStatus;
import com.schoolmanagement.finance.domain.model.StudentFeeAccount;
import com.schoolmanagement.finance.domain.model.StudentOptionalFee;
import com.schoolmanagement.finance.domain.model.StudentScholarship;
import com.schoolmanagement.finance.domain.repository.FeeCategoryRepository;
import com.schoolmanagement.finance.domain.repository.FeeDiscountRepository;
import com.schoolmanagement.finance.domain.repository.FeeInvoiceRepository;
import com.schoolmanagement.finance.domain.repository.FeeStructureRepository;
import com.schoolmanagement.finance.domain.repository.StudentOptionalFeeRepository;
import com.schoolmanagement.finance.domain.repository.StudentScholarshipRepository;
import com.schoolmanagement.finance.domain.service.InvoiceCalculator;
import com.schoolmanagement.finance.events.InvoiceIssuedEvent;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.numbering.NumberSequenceService;
import com.schoolmanagement.shared.numbering.SequenceType;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Issues term invoices for every ACTIVE enrollment from the ACTIVE fee structure of the student's grade level.
 * Idempotent: a student who already has a (non-cancelled) invoice for the term is skipped, and the database's
 * partial unique index makes a second invoice impossible even under concurrency. Annual charges (items without a
 * term) go on the student's first invoice of the year. Existing credit is applied to the new invoice at once.
 */
@Service
public class GenerateInvoicesUseCase {

    private final FeeStructureRepository structures;
    private final FeeInvoiceRepository invoices;
    private final FeeCategoryRepository categories;
    private final StudentOptionalFeeRepository optionalFees;
    private final FeeDiscountRepository discounts;
    private final StudentScholarshipRepository awards;
    private final FeeAccounts accounts;
    private final PaymentPostingService posting;
    private final NumberSequenceService numbers;
    private final CoreApi core;
    private final StudentsApi students;
    private final ApplicationEventPublisher events;
    private final FinanceProperties properties;
    private final Clock clock;

    public GenerateInvoicesUseCase(FeeStructureRepository structures, FeeInvoiceRepository invoices,
                                   FeeCategoryRepository categories, StudentOptionalFeeRepository optionalFees,
                                   FeeDiscountRepository discounts, StudentScholarshipRepository awards,
                                   FeeAccounts accounts, PaymentPostingService posting, NumberSequenceService numbers,
                                   CoreApi core, StudentsApi students, ApplicationEventPublisher events,
                                   FinanceProperties properties, Clock clock) {
        this.structures = structures;
        this.invoices = invoices;
        this.categories = categories;
        this.optionalFees = optionalFees;
        this.discounts = discounts;
        this.awards = awards;
        this.accounts = accounts;
        this.posting = posting;
        this.numbers = numbers;
        this.core = core;
        this.students = students;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public InvoiceGenerationResponse generate(GenerateInvoicesRequest request) {
        CoreApi.TermSummary term = core.findTerm(request.termId())
                .orElseThrow(() -> new ResourceNotFoundException("Term", request.termId()));
        UUID yearId = term.academicYearId();
        List<StudentsApi.EnrollmentSummary> enrollments;
        if (request.studentId() != null) {
            enrollments = students.findEnrollment(request.studentId(), yearId).filter(e -> "ACTIVE".equals(e.status()))
                    .map(List::of).orElseThrow(() -> new BusinessRuleViolationException("NOT_ENROLLED",
                            "The student has no active enrollment in " + term.academicYearName() + "."));
        } else if (request.classId() != null) {
            enrollments = students.activeEnrollmentsOfClass(request.classId());
        } else {
            enrollments = students.activeEnrollments(yearId);
        }
        enrollments = enrollments.stream().filter(e -> yearId.equals(e.academicYearId())).toList();

        Map<UUID, UUID> gradeOfClass = core.classesOfYear(yearId).stream()
                .collect(Collectors.toMap(CoreApi.ClassSummary::id, CoreApi.ClassSummary::gradeLevelId));
        Map<UUID, FeeStructure> structureOfGrade = structures.findActiveOfYear(yearId).stream()
                .collect(Collectors.toMap(FeeStructure::getGradeLevelId, Function.identity(), (a, b) -> a));
        Set<UUID> invoicedForTerm = new HashSet<>(invoices.studentsInvoicedForTerm(yearId, term.id()));
        Set<UUID> invoicedInYear = new HashSet<>(invoices.studentsInvoicedInYear(yearId));
        List<UUID> studentIds = enrollments.stream().map(StudentsApi.EnrollmentSummary::studentId).toList();
        Map<UUID, Set<UUID>> subscriptions = new HashMap<>();
        Map<UUID, List<FeeDiscount>> discountsOf = new HashMap<>();
        Map<UUID, List<StudentScholarship>> awardsOf = new HashMap<>();
        if (!studentIds.isEmpty()) {
            for (StudentOptionalFee o : optionalFees.findByAcademicYearIdAndStudentIdIn(yearId, studentIds)) {
                subscriptions.computeIfAbsent(o.getStudentId(), k -> new HashSet<>()).add(o.getCategory().getId());
            }
            discounts.findByStudentIdIn(studentIds).forEach(d -> discountsOf.computeIfAbsent(d.getStudentId(), k -> new ArrayList<>()).add(d));
            awards.findByStudentIdIn(studentIds).forEach(a -> awardsOf.computeIfAbsent(a.getStudentId(), k -> new ArrayList<>()).add(a));
        }
        Map<UUID, FeeCategory> categoryById = categories.findAll().stream()
                .collect(Collectors.toMap(FeeCategory::getId, Function.identity()));

        UUID schoolId = TenantContext.requireSchoolId();
        String code = core.findSchool(schoolId).orElseThrow().code().toUpperCase(Locale.ROOT);
        String yearKey = yearKey(term);
        LocalDate today = LocalDate.now(clock);
        LocalDate defaultDue = term.startDate().plusDays(properties.invoiceDueDays());

        int created = 0, already = 0, noStructure = 0, nothing = 0;
        BigDecimal billed = Money.ZERO;
        for (StudentsApi.EnrollmentSummary enrollment : enrollments) {
            UUID studentId = enrollment.studentId();
            if (invoicedForTerm.contains(studentId)) {
                already++;
                continue;
            }
            FeeStructure structure = structureOfGrade.get(gradeOfClass.get(enrollment.classId()));
            if (structure == null) {
                noStructure++;
                continue;
            }
            List<InvoiceCalculator.Charge> charges = structure.itemsFor(term.id(), !invoicedInYear.contains(studentId)).stream()
                    .map(GenerateInvoicesUseCase::charge).toList();
            InvoiceCalculator.Result result = InvoiceCalculator.calculate(charges, enrollment.boarder(),
                    subscriptions.getOrDefault(studentId, Set.of()),
                    discountsOf.getOrDefault(studentId, List.of()).stream().filter(d -> d.appliesToYear(yearId))
                            .map(d -> new InvoiceCalculator.Discount(d.getCategory() == null ? null : d.getCategory().getId(),
                                    d.getType(), d.getValue())).toList(),
                    awardsOf.getOrDefault(studentId, List.of()).stream().filter(a -> a.covers(term.startDate()))
                            .map(a -> new InvoiceCalculator.Award(a.getScholarship().getType(), a.getScholarship().getValue()))
                            .toList());
            if (result.isEmpty()) {
                nothing++;
                continue;
            }
            StudentFeeAccount account = accounts.lock(studentId);
            if (invoices.existsByStudentIdAndAcademicYearIdAndTermIdAndStatusNot(studentId, yearId, term.id(), InvoiceStatus.CANCELLED)) {
                already++; // issued by a concurrent run after we read the list
                continue;
            }
            String number = numbers.nextFormatted(schoolId, SequenceType.INVOICE, yearKey, code + "-INV-" + yearKey + "-", 5);
            List<FeeInvoice.Line> lines = result.lines().stream().map(l -> new FeeInvoice.Line(categoryById.get(l.categoryId()),
                    l.description(), l.unitAmount(), l.discountAmount())).toList();
            LocalDate due = result.dueDate() != null ? result.dueDate() : defaultDue;
            FeeInvoice invoice = invoices.save(new FeeInvoice(account, yearId, term.id(), number, today,
                    due.isBefore(today) ? today : due, lines));
            invoices.flush();
            invoicedForTerm.add(studentId);
            invoicedInYear.add(studentId);
            posting.applyCredit(studentId);
            created++;
            billed = Money.add(billed, invoice.getTotalAmount());
            events.publishEvent(new InvoiceIssuedEvent(schoolId, invoice.getId(), studentId, number, invoice.getTotalAmount(),
                    invoice.getDueDate(), yearId, term.id(), clock.instant()));
        }
        return new InvoiceGenerationResponse(created, already, noStructure, nothing, billed);
    }

    /** "2027" → 2027, "2026/2027" → 2027, other names → the year the term starts. */
    static String yearKey(CoreApi.TermSummary term) {
        var matcher = java.util.regex.Pattern.compile("(\\d{4})(?!.*\\d{4})").matcher(term.academicYearName() == null ? "" : term.academicYearName());
        return matcher.find() ? matcher.group(1) : Integer.toString(term.startDate().getYear());
    }

    private static InvoiceCalculator.Charge charge(FeeStructureItem item) {
        return new InvoiceCalculator.Charge(item.getCategory().getId(), item.getCategory().getName(),
                item.getCategory().getAppliesTo(), item.getAmount(), item.getDueDate());
    }
}
