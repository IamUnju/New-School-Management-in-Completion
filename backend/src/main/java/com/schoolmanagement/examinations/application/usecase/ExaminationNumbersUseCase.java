package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.application.dto.request.ReviewDecisionRequest;
import com.schoolmanagement.examinations.application.dto.response.CandidateResponse;
import com.schoolmanagement.examinations.application.dto.response.ExaminationNumberResponse;
import com.schoolmanagement.examinations.domain.model.Examination;
import com.schoolmanagement.examinations.domain.model.ExaminationClearanceRule;
import com.schoolmanagement.examinations.domain.model.ExaminationNumber;
import com.schoolmanagement.examinations.domain.repository.ExaminationNumberRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationRepository;
import com.schoolmanagement.finance.FinanceApi;
import com.schoolmanagement.identity.IdentityApi;
import com.schoolmanagement.identity.UserAccountSummary;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Candidates with their fee clearance and numbers, Head Teacher overrides and reviews. */
@Service
public class ExaminationNumbersUseCase {

    /** ALL, WITH_NUMBER, WITHOUT_NUMBER, CLEARED_WITHOUT_NUMBER (should not happen while open), REVIEW. */
    public enum CandidateFilter {
        ALL,
        WITH_NUMBER,
        WITHOUT_NUMBER,
        REVIEW
    }

    private final ExaminationRepository examinations;
    private final ExaminationNumberRepository numbers;
    private final ExaminationEligibilityService eligibility;
    private final FinanceApi finance;
    private final StudentsApi students;
    private final CoreApi core;
    private final IdentityApi identity;
    private final AuditApi audit;

    public ExaminationNumbersUseCase(ExaminationRepository examinations, ExaminationNumberRepository numbers,
                                     ExaminationEligibilityService eligibility, FinanceApi finance, StudentsApi students,
                                     CoreApi core, IdentityApi identity, AuditApi audit) {
        this.examinations = examinations;
        this.numbers = numbers;
        this.eligibility = eligibility;
        this.finance = finance;
        this.students = students;
        this.core = core;
        this.identity = identity;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<CandidateResponse> candidates(UUID examinationId, UUID classId, CandidateFilter filter, String query,
                                                      int page, int size) {
        Examination exam = examinations.findDetailed(examinationId)
                .orElseThrow(() -> new ResourceNotFoundException("Examination", examinationId));
        List<StudentsApi.EnrollmentSummary> enrollments = classId == null ? students.activeEnrollments(exam.getAcademicYearId())
                : students.activeEnrollmentsOfClass(classId);
        Map<UUID, CoreApi.ClassSummary> classes = core.classesOfYear(exam.getAcademicYearId()).stream()
                .collect(Collectors.toMap(CoreApi.ClassSummary::id, Function.identity()));
        Map<UUID, ExaminationNumber> byStudent = numbers.findByExaminationId(examinationId).stream()
                .collect(Collectors.toMap(ExaminationNumber::getStudentId, Function.identity()));
        Map<UUID, StudentsApi.StudentSummary> people = students.findStudents(enrollments.stream()
                .map(StudentsApi.EnrollmentSummary::studentId).toList()).stream()
                .collect(Collectors.toMap(StudentsApi.StudentSummary::id, Function.identity()));
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

        List<StudentsApi.EnrollmentSummary> selected = new ArrayList<>();
        for (StudentsApi.EnrollmentSummary e : enrollments) {
            if (!exam.getAcademicYearId().equals(e.academicYearId())) {
                continue;
            }
            ExaminationNumber n = byStudent.get(e.studentId());
            boolean keep = switch (filter == null ? CandidateFilter.ALL : filter) {
                case ALL -> true;
                case WITH_NUMBER -> n != null && n.isActive();
                case WITHOUT_NUMBER -> n == null || !n.isActive();
                case REVIEW -> n != null && n.isReviewRequired();
            };
            StudentsApi.StudentSummary s = people.get(e.studentId());
            if (keep && !q.isEmpty()) {
                keep = s != null && (s.fullName().toLowerCase(Locale.ROOT).contains(q)
                        || s.admissionNumber().toLowerCase(Locale.ROOT).contains(q)
                        || (n != null && n.getNumber().toLowerCase(Locale.ROOT).contains(q)));
            }
            if (keep) {
                selected.add(e);
            }
        }
        selected.sort(Comparator.comparing((StudentsApi.EnrollmentSummary e) -> classes.containsKey(e.classId()) ? classes.get(e.classId()).name() : "")
                .thenComparing(e -> people.containsKey(e.studentId()) ? people.get(e.studentId()).fullName() : ""));

        int pageSize = Math.min(Math.max(size, 1), PageRequests.MAX_SIZE);
        int current = Math.max(page, 0);
        int from = Math.min(current * pageSize, selected.size());
        List<StudentsApi.EnrollmentSummary> slice = selected.subList(from, Math.min(from + pageSize, selected.size()));
        Map<UUID, FinanceApi.FeeStatus> fees = finance.getFeeStatuses(slice.stream().map(StudentsApi.EnrollmentSummary::studentId).toList(),
                exam.getAcademicYearId(), exam.getTermId());
        Map<UUID, String> users = new HashMap<>();
        List<CandidateResponse> content = slice.stream().map(e -> {
            CoreApi.ClassSummary c = classes.get(e.classId());
            UUID grade = c == null ? null : c.gradeLevelId();
            Optional<ExaminationClearanceRule> rule = exam.ruleFor(grade);
            FinanceApi.FeeStatus fee = fees.get(e.studentId());
            BigDecimal percent = fee == null ? null : rule.map(r -> fee.percentPaid(r.isIncludeArrears())).orElse(fee.percentPaid());
            boolean cleared = fee != null && rule.isPresent() && rule.get().isSatisfiedBy(fee.percentPaid(), fee.percentPaidWithArrears());
            StudentsApi.StudentSummary s = people.get(e.studentId());
            ExaminationNumber n = byStudent.get(e.studentId());
            return new CandidateResponse(e.studentId(), s == null ? null : s.fullName(), s == null ? null : s.admissionNumber(),
                    e.classId(), c == null ? null : c.name(), grade, fee == null ? null : fee.billed(),
                    fee == null ? null : fee.paid(), fee == null ? null : fee.arrears(), percent,
                    rule.map(ExaminationClearanceRule::getMinimumPercentPaid).orElse(null), cleared,
                    n == null ? null : new CandidateResponse.Number(n.getId(), n.getNumber(), n.getStatus().name(),
                            n.getIssuedVia().name(), n.getIssuedAt(), n.getOverrideReason(),
                            n.getOverrideBy() == null ? null : users.computeIfAbsent(n.getOverrideBy(),
                                    id -> identity.findUser(id).map(UserAccountSummary::displayName).orElse("")),
                            n.isReviewRequired(), n.getReviewReason()));
        }).toList();
        int totalPages = selected.isEmpty() ? 0 : (selected.size() + pageSize - 1) / pageSize;
        return new PageResponse<>(content, current, pageSize, selected.size(), totalPages, current == 0,
                current >= totalPages - 1);
    }

    @Transactional
    public ExaminationNumberResponse override(UUID examinationId, UUID studentId, String reason) {
        return toResponse(eligibility.override(examinationId, studentId, reason));
    }

    /** KEEP clears the review flag; CANCEL cancels the number (reason required). Audited. */
    @Transactional
    public ExaminationNumberResponse review(UUID numberId, ReviewDecisionRequest request) {
        ExaminationNumber number = numbers.findById(numberId)
                .orElseThrow(() -> new ResourceNotFoundException("Examination number", numberId));
        if (request.decision() == ReviewDecisionRequest.Decision.KEEP) {
            number.keep();
        } else {
            number.cancel(request.reason());
        }
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), CurrentUser.userId(),
                request.decision() == ReviewDecisionRequest.Decision.KEEP ? AuditAction.APPROVE : AuditAction.REJECT,
                "examinations", "ExaminationNumber", numberId)
                .withDetails(Map.of("decision", request.decision().name(), "reason", request.reason() == null ? "" : request.reason())));
        return toResponse(number);
    }

    @Transactional
    public ExaminationNumberResponse cancel(UUID numberId, String reason) {
        ExaminationNumber number = numbers.findById(numberId)
                .orElseThrow(() -> new ResourceNotFoundException("Examination number", numberId));
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleViolationException("REASON_REQUIRED", "Give a reason to cancel an examination number.");
        }
        number.cancel(reason);
        return toResponse(number);
    }

    @Transactional(readOnly = true)
    public List<ExaminationNumberResponse> awaitingReview() {
        return numbers.findAwaitingReview().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ExaminationNumberResponse> ofStudent(UUID studentId) {
        return numbers.findByStudent(studentId).stream().map(this::toResponse).toList();
    }

    private ExaminationNumberResponse toResponse(ExaminationNumber n) {
        StudentsApi.StudentSummary s = students.findStudent(n.getStudentId()).orElse(null);
        return new ExaminationNumberResponse(n.getId(), n.getExamination().getId(), n.getExamination().getName(),
                n.getStudentId(), s == null ? null : s.fullName(), s == null ? null : s.admissionNumber(), n.getNumber(),
                n.getStatus().name(), n.getIssuedVia().name(), n.getIssuedAt(), n.getOverrideReason(),
                n.isReviewRequired(), n.getReviewReason());
    }
}
