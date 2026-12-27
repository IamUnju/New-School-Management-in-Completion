package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.application.dto.request.ClearanceRulesRequest;
import com.schoolmanagement.examinations.application.dto.request.ExaminationRequest;
import com.schoolmanagement.examinations.application.dto.response.EvaluationResponse;
import com.schoolmanagement.examinations.application.dto.response.ExaminationResponse;
import com.schoolmanagement.examinations.domain.model.Examination;
import com.schoolmanagement.examinations.domain.model.ExaminationStatus;
import com.schoolmanagement.examinations.domain.repository.ExaminationNumberRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationRepository;
import com.schoolmanagement.examinations.events.ExaminationCreatedEvent;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Examinations (Phase 4 scope: life cycle and fee clearance rules). */
@Service
public class ManageExaminationsUseCase {

    private final ExaminationRepository examinations;
    private final ExaminationNumberRepository numbers;
    private final ExaminationEligibilityService eligibility;
    private final CoreApi core;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ManageExaminationsUseCase(ExaminationRepository examinations, ExaminationNumberRepository numbers,
                                     ExaminationEligibilityService eligibility, CoreApi core,
                                     ApplicationEventPublisher events, Clock clock) {
        this.examinations = examinations;
        this.numbers = numbers;
        this.eligibility = eligibility;
        this.core = core;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ExaminationResponse> list(UUID academicYearId, UUID termId) {
        Map<UUID, String> grades = gradeNames();
        Map<UUID, String> terms = new HashMap<>();
        return examinations.search(academicYearId, termId).stream().map(e -> toResponse(e, grades, terms)).toList();
    }

    @Transactional(readOnly = true)
    public ExaminationResponse get(UUID id) {
        return toResponse(require(id), gradeNames(), new HashMap<>());
    }

    /** Creates a PLANNED examination with a general clearance rule: 100% of fees paid, arrears included. */
    @Transactional
    public ExaminationResponse create(ExaminationRequest request) {
        CoreApi.TermSummary term = core.findTerm(request.termId())
                .orElseThrow(() -> new ResourceNotFoundException("Term", request.termId()));
        Examination exam = new Examination(term.academicYearId(), term.id(), request.name(), request.type(),
                request.startDate(), request.endDate());
        exam.replaceRules(List.of(new Examination.RuleSpec(null, Money.HUNDRED, true)));
        examinations.save(exam);
        events.publishEvent(new ExaminationCreatedEvent(TenantContext.requireSchoolId(), exam.getId(), exam.getName(),
                term.id(), clock.instant()));
        return toResponse(exam, gradeNames(), new HashMap<>());
    }

    @Transactional
    public ExaminationResponse update(UUID id, ExaminationRequest request) {
        Examination exam = require(id);
        if (!exam.getTermId().equals(request.termId())) {
            throw new BusinessRuleViolationException("TERM_FIXED", "The term of an examination cannot change.");
        }
        exam.update(request.name(), request.type(), request.startDate(), request.endDate());
        return toResponse(exam, gradeNames(), new HashMap<>());
    }

    /** Moves the examination forward; opening registration issues numbers to every cleared student at once. */
    @Transactional
    public ExaminationResponse changeStatus(UUID id, ExaminationStatus status) {
        Examination exam = require(id);
        exam.moveTo(status);
        examinations.flush();
        if (status == ExaminationStatus.REGISTRATION_OPEN) {
            eligibility.evaluateExamination(id);
        }
        return toResponse(exam, gradeNames(), new HashMap<>());
    }

    @Transactional
    public void delete(UUID id) {
        Examination exam = require(id);
        if (exam.getStatus() != ExaminationStatus.PLANNED || numbers.countByExaminationId(id) > 0) {
            throw new BusinessRuleViolationException("EXAMINATION_IN_USE", "Only a planned examination without numbers can be deleted.");
        }
        examinations.delete(exam);
    }

    /** Replaces the clearance rules; if numbers are being issued, every student is re-checked at once. */
    @Transactional
    public ExaminationResponse replaceRules(UUID id, ClearanceRulesRequest request) {
        Examination exam = require(id);
        for (ClearanceRulesRequest.Rule rule : request.rules()) {
            if (rule.gradeLevelId() != null) {
                core.findGradeLevel(rule.gradeLevelId()).orElseThrow(() -> new ResourceNotFoundException("Grade level", rule.gradeLevelId()));
            }
        }
        if (request.rules().isEmpty() && exam.issuesNumbers()) {
            throw new BusinessRuleViolationException("NO_CLEARANCE_RULE", "An open examination needs at least one clearance rule.");
        }
        exam.replaceRules(request.rules().stream()
                .map(r -> new Examination.RuleSpec(r.gradeLevelId(), r.minimumPercentPaid(), r.arrears())).toList());
        examinations.flush();
        if (exam.issuesNumbers()) {
            eligibility.evaluateExamination(id);
        }
        return toResponse(exam, gradeNames(), new HashMap<>());
    }

    @Transactional
    public EvaluationResponse reevaluate(UUID id) {
        Examination exam = require(id);
        if (!exam.issuesNumbers()) {
            throw new BusinessRuleViolationException("EXAMINATION_NOT_OPEN",
                    "Open registration first: numbers are issued only while registration is open or the examination is in progress.");
        }
        return eligibility.evaluateExamination(id);
    }

    private Examination require(UUID id) {
        return examinations.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Examination", id));
    }

    private ExaminationResponse toResponse(Examination e, Map<UUID, String> grades, Map<UUID, String> terms) {
        String termName = terms.computeIfAbsent(e.getTermId(), t -> core.findTerm(t)
                .map(x -> x.name() + " " + x.academicYearName()).orElse(""));
        List<ExaminationResponse.Rule> rules = e.getClearanceRules().stream()
                .sorted(Comparator.comparing(r -> r.getGradeLevelId() == null ? "" : grades.getOrDefault(r.getGradeLevelId(), "~")))
                .map(r -> new ExaminationResponse.Rule(r.getId(), r.getGradeLevelId(),
                        r.getGradeLevelId() == null ? null : grades.get(r.getGradeLevelId()), r.getMinimumPercentPaid(),
                        r.isIncludeArrears()))
                .toList();
        return new ExaminationResponse(e.getId(), e.getAcademicYearId(), e.getTermId(), termName, e.getName(),
                e.getType().name(), e.getStartDate(), e.getEndDate(), e.getStatus().name(),
                e.getStatus() == ExaminationStatus.CLOSED || e.getStatus() == ExaminationStatus.MARKING ? null : e.getStatus().next().name(), e.issuesNumbers(),
                numbers.countByExaminationId(e.getId()), rules);
    }

    private Map<UUID, String> gradeNames() {
        Map<UUID, String> names = new HashMap<>();
        core.gradeLevelsInOrder().forEach(g -> names.put(g.id(), g.name()));
        return names;
    }
}
