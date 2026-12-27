package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.application.dto.response.EvaluationResponse;
import com.schoolmanagement.examinations.domain.model.Examination;
import com.schoolmanagement.examinations.domain.model.ExaminationClearanceRule;
import com.schoolmanagement.examinations.domain.model.ExaminationNumber;
import com.schoolmanagement.examinations.domain.model.ExaminationStatus;
import com.schoolmanagement.examinations.domain.repository.ExaminationNumberRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationRepository;
import com.schoolmanagement.examinations.domain.service.ExaminationNumberFormat;
import com.schoolmanagement.examinations.events.ExaminationNumberIssuedEvent;
import com.schoolmanagement.finance.FinanceApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.numbering.NumberSequenceService;
import com.schoolmanagement.shared.numbering.SequenceType;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Issues examination numbers when fees are cleared. For each examination that is REGISTRATION_OPEN or IN_PROGRESS
 * the clearance rule of the student's grade level (else the general rule) is compared with the fee status read
 * through {@link FinanceApi#getFeeStatuses}; a cleared student without a number receives
 * {SCHOOL}-{YEAR}-T{TERM}-{GRADE}-{NNNN}. Issuing holds the examination row lock (SELECT ... FOR UPDATE), so
 * concurrent payments can never give one student two numbers or two students the same number.
 *
 * <p>Triggered by PaymentConfirmedEvent, PaymentReversedEvent (review only), opening registration, a change of
 * clearance rules and the manual "re-evaluate" action.
 */
@Service
public class ExaminationEligibilityService {

    private final ExaminationRepository examinations;
    private final ExaminationNumberRepository numbers;
    private final NumberSequenceService sequences;
    private final FinanceApi finance;
    private final StudentsApi students;
    private final CoreApi core;
    private final AuditApi audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ExaminationEligibilityService(ExaminationRepository examinations, ExaminationNumberRepository numbers,
                                         NumberSequenceService sequences, FinanceApi finance, StudentsApi students,
                                         CoreApi core, AuditApi audit, ApplicationEventPublisher events, Clock clock) {
        this.examinations = examinations;
        this.numbers = numbers;
        this.sequences = sequences;
        this.finance = finance;
        this.students = students;
        this.core = core;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    /** Re-checks one student in every examination that is issuing numbers (after a payment). */
    @Transactional
    public EvaluationResponse evaluateStudent(UUID studentId) {
        EvaluationResponse total = new EvaluationResponse(0, 0, 0, 0);
        for (UUID examinationId : examinations.findIdsByStatusIn(ExaminationStatus.ISSUING)) {
            total = add(total, evaluate(examinationId, List.of(studentId)));
        }
        return total;
    }

    /** Re-checks every student enrolled in the examination's year. */
    @Transactional
    public EvaluationResponse evaluateExamination(UUID examinationId) {
        return evaluate(examinationId, null);
    }

    /**
     * After a reversal: numbers of the student that no longer meet the rule are flagged for Head Teacher review.
     * Nothing is deleted or cancelled automatically.
     *
     * @return how many numbers were flagged
     */
    @Transactional
    public int reviewAfterReversal(UUID studentId) {
        int flagged = 0;
        for (ExaminationNumber number : numbers.findActiveOfStudentInExams(studentId, ExaminationStatus.ISSUING)) {
            Examination exam = examinations.lock(number.getExamination().getId()).orElseThrow();
            Optional<ExaminationClearanceRule> rule = exam.ruleFor(number.getGradeLevelId());
            if (rule.isEmpty()) {
                continue;
            }
            FinanceApi.FeeStatus status = finance.getFeeStatus(studentId, exam.getAcademicYearId(), exam.getTermId());
            if (!rule.get().isSatisfiedBy(status.percentPaid(), status.percentPaidWithArrears())
                    && number.getIssuedVia() == com.schoolmanagement.examinations.domain.model.IssuedVia.AUTO_PAYMENT) {
                number.flagForReview("A payment was reversed: fees are now " + status.percentPaid(rule.get().isIncludeArrears())
                        + "% paid; the rule needs " + rule.get().getMinimumPercentPaid() + "%.");
                flagged++;
            }
        }
        return flagged;
    }

    /** Head Teacher override: issues (or reinstates) a number whatever the fee status, with a reason (audited). */
    @Transactional
    public ExaminationNumber override(UUID examinationId, UUID studentId, String reason) {
        Examination exam = examinations.lock(examinationId).orElseThrow(() -> new ResourceNotFoundException("Examination", examinationId));
        if (!exam.issuesNumbers()) {
            throw new BusinessRuleViolationException("EXAMINATION_NOT_OPEN",
                    "Examination numbers are issued only while registration is open or the examination is in progress.");
        }
        StudentsApi.EnrollmentSummary enrollment = students.findEnrollment(studentId, exam.getAcademicYearId())
                .filter(e -> "ACTIVE".equals(e.status()))
                .orElseThrow(() -> new BusinessRuleViolationException("NOT_ENROLLED",
                        "The student is not actively enrolled in the examination's year."));
        UUID by = CurrentUser.userId();
        OffsetDateTime now = OffsetDateTime.now(clock);
        Optional<ExaminationNumber> existing = numbers.findByExaminationIdAndStudentId(examinationId, studentId);
        ExaminationNumber number;
        if (existing.isPresent()) {
            number = existing.get();
            number.reinstate(by, reason, now);
        } else {
            Context context = context(exam);
            UUID grade = context.gradeOfClass().get(enrollment.classId());
            number = numbers.save(ExaminationNumber.override(exam, studentId, grade, nextNumber(context, grade), now, by, reason));
        }
        numbers.flush();
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), by, AuditAction.OVERRIDE, "examinations",
                "ExaminationNumber", number.getId()).withDetails(Map.of("examination", exam.getName(),
                "studentId", studentId.toString(), "number", number.getNumber(), "reason", reason.trim())));
        publish(exam, number);
        return number;
    }

    // ------------------------------------------------------------------------------------------------

    private EvaluationResponse evaluate(UUID examinationId, Collection<UUID> onlyStudents) {
        Examination exam = examinations.lock(examinationId).orElseThrow(() -> new ResourceNotFoundException("Examination", examinationId));
        if (!exam.issuesNumbers() || exam.getClearanceRules().isEmpty()) {
            return new EvaluationResponse(0, 0, 0, 0);
        }
        List<StudentsApi.EnrollmentSummary> enrollments;
        if (onlyStudents == null) {
            enrollments = students.activeEnrollments(exam.getAcademicYearId());
        } else {
            enrollments = new ArrayList<>();
            for (UUID id : onlyStudents) {
                students.findEnrollment(id, exam.getAcademicYearId()).filter(e -> "ACTIVE".equals(e.status())).ifPresent(enrollments::add);
            }
        }
        if (enrollments.isEmpty()) {
            return new EvaluationResponse(0, 0, 0, 0);
        }
        Map<UUID, ExaminationNumber> existing = numbers.findByExaminationId(examinationId).stream()
                .collect(Collectors.toMap(ExaminationNumber::getStudentId, Function.identity()));
        Map<UUID, FinanceApi.FeeStatus> fees = finance.getFeeStatuses(
                enrollments.stream().map(StudentsApi.EnrollmentSummary::studentId).toList(),
                exam.getAcademicYearId(), exam.getTermId());
        Context context = context(exam);
        int issued = 0, notCleared = 0, already = 0, withoutRule = 0;
        for (StudentsApi.EnrollmentSummary enrollment : enrollments) {
            if (existing.containsKey(enrollment.studentId())) {
                already++;
                continue;
            }
            UUID grade = context.gradeOfClass().get(enrollment.classId());
            Optional<ExaminationClearanceRule> rule = exam.ruleFor(grade);
            if (rule.isEmpty()) {
                withoutRule++;
                continue;
            }
            FinanceApi.FeeStatus status = fees.get(enrollment.studentId());
            if (status == null || !rule.get().isSatisfiedBy(status.percentPaid(), status.percentPaidWithArrears())) {
                notCleared++;
                continue;
            }
            ExaminationNumber number = numbers.save(ExaminationNumber.automatic(exam, enrollment.studentId(), grade,
                    nextNumber(context, grade), OffsetDateTime.now(clock)));
            numbers.flush();
            publish(exam, number);
            issued++;
        }
        return new EvaluationResponse(issued, notCleared, already, withoutRule);
    }

    private record Context(UUID schoolId, String schoolCode, String yearName, java.time.LocalDate yearStart, int termNumber,
                           UUID examinationId, Map<UUID, UUID> gradeOfClass, Map<UUID, String> gradeCode) {
    }

    private Context context(Examination exam) {
        UUID schoolId = TenantContext.requireSchoolId();
        CoreApi.SchoolSummary school = core.findSchool(schoolId).orElseThrow();
        CoreApi.TermSummary term = core.findTerm(exam.getTermId()).orElseThrow(() -> new ResourceNotFoundException("Term", exam.getTermId()));
        CoreApi.AcademicYearSummary year = core.findAcademicYear(exam.getAcademicYearId()).orElseThrow();
        Map<UUID, UUID> gradeOfClass = new HashMap<>();
        core.classesOfYear(exam.getAcademicYearId()).forEach(c -> gradeOfClass.put(c.id(), c.gradeLevelId()));
        Map<UUID, String> codes = new HashMap<>();
        core.gradeLevelsInOrder().forEach(g -> codes.put(g.id(), g.code()));
        return new Context(schoolId, school.code(), year.name(), year.startDate(), term.termNumber(), exam.getId(),
                gradeOfClass, codes);
    }

    private String nextNumber(Context context, UUID gradeLevelId) {
        String gradeCode = gradeLevelId == null ? "X" : context.gradeCode().getOrDefault(gradeLevelId, "X");
        long sequence = sequences.next(context.schoolId(), SequenceType.EXAMINATION,
                ExaminationNumberFormat.scope(context.examinationId(), gradeCode));
        return ExaminationNumberFormat.format(context.schoolCode(), context.yearName(), context.yearStart(),
                context.termNumber(), gradeCode, sequence);
    }

    private void publish(Examination exam, ExaminationNumber number) {
        events.publishEvent(new ExaminationNumberIssuedEvent(TenantContext.requireSchoolId(), exam.getId(), exam.getName(),
                number.getId(), number.getStudentId(), number.getNumber(), number.getIssuedVia().name(), clock.instant()));
    }

    private static EvaluationResponse add(EvaluationResponse a, EvaluationResponse b) {
        return new EvaluationResponse(a.issued() + b.issued(), a.notCleared() + b.notCleared(),
                a.alreadyIssued() + b.alreadyIssued(), a.withoutRule() + b.withoutRule());
    }
}
