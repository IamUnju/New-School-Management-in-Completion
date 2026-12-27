package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.audit.ApprovalApi;
import com.schoolmanagement.audit.AuditAction;
import com.schoolmanagement.audit.AuditActivity;
import com.schoolmanagement.audit.AuditApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.application.dto.request.ResultRequests;
import com.schoolmanagement.examinations.application.dto.response.GradingResponses;
import com.schoolmanagement.examinations.application.dto.response.ResultResponses;
import com.schoolmanagement.examinations.domain.model.Assessment;
import com.schoolmanagement.examinations.domain.model.CommentType;
import com.schoolmanagement.examinations.domain.model.Examination;
import com.schoolmanagement.examinations.domain.model.ExaminationStatus;
import com.schoolmanagement.examinations.domain.model.ReportCard;
import com.schoolmanagement.examinations.domain.model.ReportCardStatus;
import com.schoolmanagement.examinations.domain.model.ResultApproval;
import com.schoolmanagement.examinations.domain.model.ResultStatus;
import com.schoolmanagement.examinations.domain.model.StudentResult;
import com.schoolmanagement.examinations.domain.repository.AssessmentRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationRepository;
import com.schoolmanagement.examinations.domain.repository.ReportCardRepository;
import com.schoolmanagement.examinations.domain.repository.ResultApprovalRepository;
import com.schoolmanagement.examinations.domain.repository.StudentResultRepository;
import com.schoolmanagement.examinations.domain.service.GradingScheme;
import com.schoolmanagement.examinations.events.ResultsApprovedEvent;
import com.schoolmanagement.examinations.events.ResultsPublishedEvent;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Review of computed results per class (broadsheet), approval or rejection per class, publication of the whole
 * examination, report cards and their comments.
 */
@Service
public class ResultsUseCase {

    private final ExaminationRepository examinations;
    private final StudentResultRepository results;
    private final ReportCardRepository reportCards;
    private final ResultApprovalRepository approvals;
    private final AssessmentRepository assessments;
    private final GradingLookup grading;
    private final ExaminationAccess access;
    private final AcademicsApi academics;
    private final CoreApi core;
    private final StudentsApi students;
    private final AuditApi audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final ApprovalApi workflows;

    public static final String ENTITY = "Examination";

    public ResultsUseCase(ExaminationRepository examinations, StudentResultRepository results, ReportCardRepository reportCards,
                          ResultApprovalRepository approvals, AssessmentRepository assessments, GradingLookup grading,
                          ExaminationAccess access, AcademicsApi academics, CoreApi core, StudentsApi students,
                          AuditApi audit, ApplicationEventPublisher events, Clock clock, ApprovalApi workflows) {
        this.workflows = workflows;
        this.examinations = examinations;
        this.results = results;
        this.reportCards = reportCards;
        this.approvals = approvals;
        this.assessments = assessments;
        this.grading = grading;
        this.access = access;
        this.academics = academics;
        this.core = core;
        this.students = students;
        this.audit = audit;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ResultResponses.ResultsOverview overview(UUID examinationId) {
        Examination exam = require(examinationId);
        Map<UUID, List<ReportCard>> cardsByClass = reportCards.findByExaminationId(examinationId).stream()
                .filter(c -> c.getClassId() != null).collect(Collectors.groupingBy(ReportCard::getClassId));
        Map<UUID, String> gradeNames = core.gradeLevelsInOrder().stream()
                .collect(Collectors.toMap(CoreApi.GradeLevelSummary::id, CoreApi.GradeLevelSummary::name));
        Map<UUID, UUID> classOfClassSubject = academics.classSubjectsOfYear(exam.getAcademicYearId()).stream()
                .collect(Collectors.toMap(AcademicsApi.ClassSubjectSummary::id, AcademicsApi.ClassSubjectSummary::classId));
        List<Assessment> papers = assessments.findByExaminationId(examinationId);
        List<ResultResponses.ClassResults> classes = new ArrayList<>();
        for (CoreApi.ClassSummary c : core.classesOfYear(exam.getAcademicYearId())) {
            List<ReportCard> cards = cardsByClass.getOrDefault(c.id(), List.of());
            List<Assessment> classPapers = papers.stream().filter(p -> c.id().equals(classOfClassSubject.get(p.getClassSubjectId()))).toList();
            if (cards.isEmpty() && classPapers.isEmpty()) {
                continue;
            }
            Set<ReportCardStatus> statuses = cards.stream().map(ReportCard::getStatus).collect(Collectors.toSet());
            String status = cards.isEmpty() ? "NONE" : statuses.size() == 1 ? statuses.iterator().next().name() : "MIXED";
            BigDecimal average = average(cards.stream().map(ReportCard::getAverage).toList());
            ReportCard sample = cards.stream().filter(r -> r.getRejectionReason() != null || r.getApprovedAt() != null).findFirst().orElse(null);
            classes.add(new ResultResponses.ClassResults(c.id(), c.name(), gradeNames.get(c.gradeLevelId()), cards.size(), status,
                    average, sample == null ? null : sample.getRejectionReason(), sample == null ? null : sample.getApprovedAt(),
                    (int) classPapers.stream().filter(Assessment::marksSubmitted).count(), classPapers.size()));
        }
        boolean allApproved = !classes.isEmpty() && classes.stream()
                .allMatch(c -> "APPROVED".equals(c.status()) || "NONE".equals(c.status()))
                && classes.stream().anyMatch(c -> "APPROVED".equals(c.status()));
        java.util.Optional<ApprovalApi.Status> publication = workflows.status(ApprovalApi.RESULT_PUBLICATION, ENTITY, exam.getId())
                .filter(ApprovalApi.Status::pending);
        return new ResultResponses.ResultsOverview(exam.getId(), exam.getName(), exam.getStatus().name(), exam.acceptsResults(),
                allApproved && exam.getStatus() == ExaminationStatus.MARKING && publication.isEmpty(), classes,
                publication.isPresent(), publication.map(ApprovalApi.Status::waitingForRole).orElse(null));
    }

    @Transactional(readOnly = true)
    public ResultResponses.Broadsheet broadsheet(UUID examinationId, UUID classId) {
        Examination exam = require(examinationId);
        CoreApi.ClassSummary schoolClass = core.findClass(classId).orElseThrow(() -> new ResourceNotFoundException("Class", classId));
        List<ReportCard> cards = reportCards.findByExaminationIdAndClassId(examinationId, classId);
        List<StudentResult> rows = results.findByExaminationIdAndClassId(examinationId, classId);
        Map<UUID, StudentsApi.StudentSummary> people = students.findStudents(cards.stream().map(ReportCard::getStudentId).toList())
                .stream().collect(Collectors.toMap(StudentsApi.StudentSummary::id, Function.identity()));
        List<ResultResponses.SubjectColumn> subjects = rows.stream().map(StudentResult::getSubjectId).distinct()
                .map(id -> academics.findSubject(id).map(s -> new ResultResponses.SubjectColumn(id, s.code(), s.name()))
                        .orElse(new ResultResponses.SubjectColumn(id, "?", "?")))
                .sorted(Comparator.comparing(ResultResponses.SubjectColumn::name)).toList();
        Map<UUID, Map<UUID, ResultResponses.Cell>> cells = new HashMap<>();
        rows.forEach(r -> cells.computeIfAbsent(r.getStudentId(), k -> new HashMap<>()).put(r.getSubjectId(),
                new ResultResponses.Cell(r.getPercentage(), r.getGrade(), r.getPoints(),
                        r.getSubjectPosition() == null ? null : r.getSubjectPosition().intValue())));
        List<ResultResponses.BroadsheetRow> sheet = cards.stream()
                .sorted(Comparator.comparing((ReportCard c) -> c.getClassPosition() == null ? Short.MAX_VALUE : c.getClassPosition())
                        .thenComparing(c -> people.containsKey(c.getStudentId()) ? people.get(c.getStudentId()).fullName() : ""))
                .map(c -> {
                    StudentsApi.StudentSummary s = people.get(c.getStudentId());
                    return new ResultResponses.BroadsheetRow(c.getStudentId(), c.getId(), s == null ? null : s.admissionNumber(),
                            s == null ? null : s.fullName(), cells.getOrDefault(c.getStudentId(), Map.of()), c.getAverage(),
                            c.getGrade(), c.getTotalPoints(), c.getDivision(), toInt(c.getClassPosition()),
                            toInt(c.getGradeLevelPosition()), c.getStatus().name());
                })
                .toList();
        Map<String, Long> gradeCounts = new TreeMap<>(cards.stream().filter(c -> c.getGrade() != null)
                .collect(Collectors.groupingBy(ReportCard::getGrade, Collectors.counting())));
        Map<String, Long> divisionCounts = new TreeMap<>(cards.stream().filter(c -> c.getDivision() != null)
                .collect(Collectors.groupingBy(ReportCard::getDivision, Collectors.counting())));
        Set<ReportCardStatus> statuses = cards.stream().map(ReportCard::getStatus).collect(Collectors.toSet());
        String status = cards.isEmpty() ? "NONE" : statuses.size() == 1 ? statuses.iterator().next().name() : "MIXED";
        String gradingType = grading.schemeForClass(classId).map(s -> s.competency() ? "COMPETENCY" : "PERCENTAGE").orElse("PERCENTAGE");
        return new ResultResponses.Broadsheet(exam.getId(), exam.getName(), classId, schoolClass.name(), gradingType, status,
                subjects, sheet, gradeCounts, divisionCounts, average(cards.stream().map(ReportCard::getAverage).toList()));
    }

    /** Approves every computed (draft) result of a class. */
    @Transactional
    public ResultResponses.ResultsOverview approveClass(UUID examinationId, UUID classId) {
        Examination exam = examinations.lock(examinationId).orElseThrow(() -> new ResourceNotFoundException("Examination", examinationId));
        List<ReportCard> cards = reportCards.findByExaminationIdAndClassId(examinationId, classId);
        if (cards.isEmpty()) {
            throw new BusinessRuleViolationException("NO_RESULTS", "Compute the results first.");
        }
        if (cards.stream().anyMatch(c -> c.getStatus() != ReportCardStatus.DRAFT)) {
            throw new BusinessRuleViolationException("INVALID_STATUS_CHANGE",
                    "Only freshly computed results can be approved: recompute rejected results after correcting the marks.");
        }
        UUID by = CurrentUser.userId();
        OffsetDateTime now = OffsetDateTime.now(clock);
        cards.forEach(c -> c.approve(by, now));
        decideResults(examinationId, classId, ResultStatus.APPROVED, null, by, now);
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), by, AuditAction.APPROVE, "examinations", "Examination",
                exam.getId()).withDetails(Map.of("examination", exam.getName(), "classId", classId.toString(),
                "reportCards", cards.size())));
        events.publishEvent(new ResultsApprovedEvent(TenantContext.requireSchoolId(), examinationId, classId, cards.size(), by,
                clock.instant()));
        return overview(examinationId);
    }

    /** Sends the results of a class back for correction, with a reason. */
    @Transactional
    public ResultResponses.ResultsOverview rejectClass(UUID examinationId, UUID classId, String reason) {
        Examination exam = examinations.lock(examinationId).orElseThrow(() -> new ResourceNotFoundException("Examination", examinationId));
        List<ReportCard> cards = reportCards.findByExaminationIdAndClassId(examinationId, classId);
        if (cards.isEmpty()) {
            throw new BusinessRuleViolationException("NO_RESULTS", "Compute the results first.");
        }
        UUID by = CurrentUser.userId();
        OffsetDateTime now = OffsetDateTime.now(clock);
        cards.forEach(c -> c.reject(reason));
        workflows.cancel(ApprovalApi.RESULT_PUBLICATION, ENTITY, examinationId);
        decideResults(examinationId, classId, ResultStatus.REJECTED, reason.trim(), by, now);
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), by, AuditAction.REJECT, "examinations", "Examination",
                exam.getId()).withDetails(Map.of("examination", exam.getName(), "classId", classId.toString(),
                "reason", reason.trim())));
        return overview(examinationId);
    }

    private void decideResults(UUID examinationId, UUID classId, ResultStatus decision, String comment, UUID by,
                               OffsetDateTime now) {
        List<ResultApproval> history = new ArrayList<>();
        for (StudentResult result : results.findByExaminationIdAndClassId(examinationId, classId)) {
            result.decide(decision);
            history.add(new ResultApproval(result.getId(), by, decision, comment, now));
        }
        approvals.saveAll(history);
    }

    /**
     * Publishes the whole examination: every class with results must be approved. Parents and students see the
     * results from now on; the examination moves to RESULTS_PUBLISHED.
     */
    @Transactional
    public ResultResponses.ResultsOverview publish(UUID examinationId) {
        Examination exam = examinations.lock(examinationId).orElseThrow(() -> new ResourceNotFoundException("Examination", examinationId));
        List<ReportCard> cards = reportCards.findByExaminationId(examinationId);
        if (cards.isEmpty()) {
            throw new BusinessRuleViolationException("NO_RESULTS", "Compute and approve the results first.");
        }
        long notApproved = cards.stream().filter(c -> c.getStatus() != ReportCardStatus.APPROVED).count();
        if (notApproved > 0) {
            throw new BusinessRuleViolationException("RESULTS_NOT_APPROVED",
                    "Approve the results of every class first (" + notApproved + " report card(s) are not approved).");
        }
        if (exam.getStatus() != ExaminationStatus.MARKING) {
            throw new BusinessRuleViolationException("EXAMINATION_NOT_MARKING", "Move the examination to MARKING before publishing its results.");
        }
        workflows.submit(ApprovalApi.RESULT_PUBLICATION, ENTITY, examinationId, "Publish results of " + exam.getName() + " ("
                + cards.size() + " report cards)", null, CurrentUser.userId());
        return overview(examinationId);
    }

    /** Publishes once the RESULT_PUBLICATION workflow is fully approved (approval listener, same transaction). */
    @Transactional
    public void completePublication(UUID examinationId, UUID by) {
        Examination exam = examinations.lock(examinationId).orElseThrow(() -> new ResourceNotFoundException("Examination", examinationId));
        List<ReportCard> cards = reportCards.findByExaminationId(examinationId);
        if (cards.stream().anyMatch(c -> c.getStatus() != ReportCardStatus.APPROVED)) {
            throw new BusinessRuleViolationException("RESULTS_NOT_APPROVED", "The results changed: approve every class again.");
        }
        exam.resultsPublished();
        OffsetDateTime now = OffsetDateTime.now(clock);
        cards.forEach(c -> c.publish(now));
        results.findByExaminationId(examinationId).forEach(StudentResult::publish);
        audit.record(AuditActivity.of(TenantContext.requireSchoolId(), by, AuditAction.PUBLISH, "examinations", "Examination",
                exam.getId()).withDetails(Map.of("examination", exam.getName(), "reportCards", cards.size())));
        events.publishEvent(new ResultsPublishedEvent(TenantContext.requireSchoolId(), exam.getId(), exam.getName(),
                cards.size(), by, clock.instant()));
    }

    // ---------------------------------------------------------------- report cards

    @Transactional(readOnly = true)
    public ResultResponses.ReportCardResponse reportCard(UUID reportCardId) {
        return toResponse(requireCard(reportCardId));
    }

    @Transactional(readOnly = true)
    public List<ResultResponses.ReportCardResponse> reportCardsOfClass(UUID examinationId, UUID classId) {
        require(examinationId);
        return reportCards.findByExaminationIdAndClassId(examinationId, classId).stream()
                .sorted(Comparator.comparing((ReportCard c) -> c.getClassPosition() == null ? Short.MAX_VALUE : c.getClassPosition()))
                .map(this::toResponse).toList();
    }

    /** Published report cards of a student, newest first (history across terms and years). */
    @Transactional(readOnly = true)
    public List<ResultResponses.ReportCardResponse> publishedOfStudent(UUID studentId) {
        return reportCards.findPublishedOfStudent(studentId).stream().map(this::toResponse).toList();
    }

    /**
     * Writes a comment: class teacher comments by the class teacher (or examination managers), head teacher comments by
     * result approvers, subject teacher comments by the teacher of that subject in the class (or managers).
     */
    @Transactional
    public ResultResponses.ReportCardResponse comment(UUID reportCardId, ResultRequests.CommentRequest request) {
        ReportCard card = requireCard(reportCardId);
        Optional<UUID> employee = access.currentEmployeeId();
        boolean allowed = switch (request.type()) {
            case HEAD_TEACHER -> access.has(ExaminationAccess.RESULTS_APPROVE);
            case CLASS_TEACHER -> access.manager() || (employee.isPresent() && card.getClassId() != null
                    && core.findClass(card.getClassId()).map(c -> employee.get().equals(c.classTeacherId())).orElse(false));
            case SUBJECT_TEACHER -> request.subjectId() != null && (access.manager() || core.findClass(card.getClassId())
                    .flatMap(c -> academics.classSubjectsOfYear(c.academicYearId()).stream()
                            .filter(cs -> cs.classId().equals(c.id()) && cs.subjectId().equals(request.subjectId())).findFirst())
                    .map(cs -> access.canWork(cs.id())).orElse(false));
        };
        if (!allowed) {
            throw new AccessDeniedException("You cannot write this kind of comment on this report card.");
        }
        card.comment(request.type(), request.subjectId(), request.text(), employee.orElse(null), CurrentUser.userId(),
                OffsetDateTime.now(clock));
        reportCards.flush();
        return toResponse(card);
    }

    ResultResponses.ReportCardResponse toResponse(ReportCard card) {
        Examination exam = require(card.getExaminationId());
        StudentsApi.StudentSummary student = students.findStudent(card.getStudentId()).orElse(null);
        String termName = core.findTerm(exam.getTermId()).map(t -> t.name() + " " + t.academicYearName()).orElse("");
        String className = card.getClassId() == null ? null : core.findClass(card.getClassId()).map(CoreApi.ClassSummary::name).orElse(null);
        String gradeName = card.getGradeLevelId() == null ? null
                : core.findGradeLevel(card.getGradeLevelId()).map(CoreApi.GradeLevelSummary::name).orElse(null);
        Optional<GradingScheme> scheme = card.getClassId() == null ? Optional.empty() : grading.schemeForClass(card.getClassId());
        Map<UUID, String> subjectComments = card.getComments().stream()
                .filter(c -> c.getType() == CommentType.SUBJECT_TEACHER)
                .collect(Collectors.toMap(c -> c.getSubjectId(), c -> c.getText(), (a, b) -> a));
        List<ResultResponses.SubjectLine> lines = results.findByExaminationIdAndStudentId(card.getExaminationId(), card.getStudentId())
                .stream()
                .map(r -> {
                    Optional<AcademicsApi.SubjectSummary> subject = academics.findSubject(r.getSubjectId());
                    String remarks = scheme.flatMap(s -> s.band(r.getGrade())).map(GradingScheme.Band::remarks).orElse(null);
                    return new ResultResponses.SubjectLine(r.getSubjectId(), subject.map(AcademicsApi.SubjectSummary::code).orElse(null),
                            subject.map(AcademicsApi.SubjectSummary::name).orElse(null), r.getPercentage(), r.getGrade(),
                            r.getPoints(), remarks, toInt(r.getSubjectPosition()), subjectComments.get(r.getSubjectId()));
                })
                .sorted(Comparator.comparing(ResultResponses.SubjectLine::subjectName, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        List<ResultResponses.Comment> comments = card.getComments().stream()
                .sorted(Comparator.comparing(c -> c.getType().ordinal()))
                .map(c -> new ResultResponses.Comment(c.getType().name(), c.getSubjectId(), c.getText())).toList();
        List<GradingResponses.Grade> key = scheme.map(s -> s.bands().stream()
                .map(b -> new GradingResponses.Grade(b.min(), b.max(), b.grade(), b.points(), b.remarks())).toList()).orElse(List.of());
        return new ResultResponses.ReportCardResponse(card.getId(), card.getStudentId(),
                student == null ? null : student.admissionNumber(), student == null ? null : student.fullName(),
                exam.getId(), exam.getName(), termName, className, gradeName,
                scheme.map(s -> s.competency() ? "COMPETENCY" : "PERCENTAGE").orElse("PERCENTAGE"), card.getStatus().name(),
                card.getAverage(), card.getGrade(), card.getTotalPoints(), card.getDivision(), toInt(card.getSubjectsCount(), 0),
                toInt(card.getClassPosition()), toInt(card.getClassSize()), toInt(card.getGradeLevelPosition()),
                toInt(card.getGradeLevelSize()), toInt(card.getDaysPresent(), 0), toInt(card.getDaysAbsent(), 0),
                card.getPublishedAt(), lines, comments, key);
    }

    private ReportCard requireCard(UUID id) {
        return reportCards.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Report card", id));
    }

    private Examination require(UUID id) {
        return examinations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Examination", id));
    }

    private static Integer toInt(Short value) {
        return value == null ? null : value.intValue();
    }

    private static int toInt(Short value, int fallback) {
        return value == null ? fallback : value.intValue();
    }

    private static BigDecimal average(List<BigDecimal> values) {
        List<BigDecimal> present = values.stream().filter(Objects::nonNull).toList();
        if (present.isEmpty()) {
            return null;
        }
        return present.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(present.size()), 2, RoundingMode.HALF_UP);
    }
}
