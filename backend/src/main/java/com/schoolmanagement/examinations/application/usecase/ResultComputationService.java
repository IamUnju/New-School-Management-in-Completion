package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.application.dto.response.ResultResponses;
import com.schoolmanagement.examinations.domain.model.Assessment;
import com.schoolmanagement.examinations.domain.model.AssessmentType;
import com.schoolmanagement.examinations.domain.model.Examination;
import com.schoolmanagement.examinations.domain.model.GradingSystem;
import com.schoolmanagement.examinations.domain.model.ReportCard;
import com.schoolmanagement.examinations.domain.model.StudentAssessment;
import com.schoolmanagement.examinations.domain.model.StudentResult;
import com.schoolmanagement.examinations.domain.repository.AssessmentRepository;
import com.schoolmanagement.examinations.domain.repository.AssessmentTypeRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationRepository;
import com.schoolmanagement.examinations.domain.repository.ReportCardRepository;
import com.schoolmanagement.examinations.domain.repository.StudentAssessmentRepository;
import com.schoolmanagement.examinations.domain.repository.StudentResultRepository;
import com.schoolmanagement.examinations.domain.service.GradingScheme;
import com.schoolmanagement.examinations.domain.service.Positions;
import com.schoolmanagement.examinations.domain.service.ResultCalculator;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Computes subject results and report cards of an examination. Re-runnable until the results are published; it holds
 * the examination row lock (SELECT ... FOR UPDATE), so two runs never interleave.
 *
 * <p>Counted marks: SUBMITTED marks of the term's continuous assessments (assessments not linked to an examination),
 * of this examination's papers, and of the papers of earlier examinations of the same term (those that ended before
 * this one started). Draft, absent and exempt marks never count. Each subject result is computed by
 * {@link ResultCalculator} with the assessment-type weights of the student's education level; positions are given
 * per class (subject and overall) and per grade level when the grading system uses positions. Ties share a position.
 */
@Service
public class ResultComputationService {

    private final ExaminationRepository examinations;
    private final AssessmentRepository assessments;
    private final StudentAssessmentRepository marks;
    private final AssessmentTypeRepository types;
    private final StudentResultRepository results;
    private final ReportCardRepository reportCards;
    private final GradingLookup grading;
    private final AcademicsApi academics;
    private final CoreApi core;
    private final StudentsApi students;
    private final Clock clock;
    private final com.schoolmanagement.audit.ApprovalApi approvals;

    public ResultComputationService(ExaminationRepository examinations, AssessmentRepository assessments,
                                    StudentAssessmentRepository marks, AssessmentTypeRepository types,
                                    StudentResultRepository results, ReportCardRepository reportCards,
                                    GradingLookup grading, AcademicsApi academics, CoreApi core, StudentsApi students,
                                    Clock clock, com.schoolmanagement.audit.ApprovalApi approvals) {
        this.approvals = approvals;
        this.examinations = examinations;
        this.assessments = assessments;
        this.marks = marks;
        this.types = types;
        this.results = results;
        this.reportCards = reportCards;
        this.grading = grading;
        this.academics = academics;
        this.core = core;
        this.students = students;
        this.clock = clock;
    }

    private record Key(UUID studentId, UUID subjectId) {
    }

    private record Outcome(UUID studentId, UUID classId, UUID gradeLevelId, GradingScheme scheme,
                           Map<UUID, ResultCalculator.SubjectOutcome> subjects, ResultCalculator.OverallOutcome overall) {
    }

    @Transactional
    public ResultResponses.ComputationResponse compute(UUID examinationId) {
        Examination exam = examinations.lock(examinationId)
                .orElseThrow(() -> new ResourceNotFoundException("Examination", examinationId));
        if (!exam.acceptsResults()) {
            throw new BusinessRuleViolationException("EXAMINATION_NOT_MARKING",
                    "Results are computed while the examination is in progress or being marked.");
        }
        List<ReportCard> existingCards = reportCards.findByExaminationId(examinationId);
        if (existingCards.stream().anyMatch(ReportCard::published)) {
            throw new BusinessRuleViolationException("RESULTS_PUBLISHED", "Published results cannot be recomputed.");
        }
        approvals.cancel(com.schoolmanagement.audit.ApprovalApi.RESULT_PUBLICATION, ResultsUseCase.ENTITY, examinationId);
        CoreApi.TermSummary term = core.findTerm(exam.getTermId()).orElseThrow();
        List<String> warnings = new ArrayList<>();

        // where each student is, and how their level is graded
        Map<UUID, CoreApi.ClassSummary> classes = core.classesOfYear(exam.getAcademicYearId()).stream()
                .collect(Collectors.toMap(CoreApi.ClassSummary::id, Function.identity()));
        Map<UUID, UUID> levelOfGrade = grading.levelOfGrade();
        Map<UUID, GradingSystem> systems = grading.byLevel();
        Map<UUID, StudentsApi.EnrollmentSummary> enrollments = students.activeEnrollments(exam.getAcademicYearId()).stream()
                .filter(e -> classes.containsKey(e.classId()))
                .collect(Collectors.toMap(StudentsApi.EnrollmentSummary::studentId, Function.identity(), (a, b) -> a));

        // weights of every assessment type per education level
        List<AssessmentType> allTypes = types.findAllWithWeights();
        Map<UUID, Map<UUID, BigDecimal>> weightsByLevel = new HashMap<>();
        for (UUID levelId : new HashSet<>(levelOfGrade.values())) {
            Map<UUID, BigDecimal> weights = new HashMap<>();
            allTypes.forEach(t -> {
                if (t.weightFor(levelId) != null) {
                    weights.put(t.getId(), t.weightFor(levelId));
                }
            });
            weightsByLevel.put(levelId, weights);
        }

        // the counted assessments and their submitted marks
        Set<UUID> earlierExams = examinations.search(exam.getAcademicYearId(), exam.getTermId()).stream()
                .filter(e -> !e.getId().equals(exam.getId()) && e.getEndDate() != null && exam.getStartDate() != null
                        && e.getEndDate().isBefore(exam.getStartDate()))
                .map(Examination::getId).collect(Collectors.toSet());
        List<Assessment> termAssessments = assessments.findByTerm(exam.getTermId()).stream()
                .filter(a -> a.getExaminationId() == null || a.getExaminationId().equals(exam.getId())
                        || earlierExams.contains(a.getExaminationId()))
                .toList();
        long unsubmittedPapers = termAssessments.stream()
                .filter(a -> exam.getId().equals(a.getExaminationId()) && !a.marksSubmitted()).count();
        if (unsubmittedPapers > 0) {
            warnings.add(unsubmittedPapers + " paper(s) of this examination have marks that are not submitted yet; they are not counted.");
        }
        List<Assessment> counted = termAssessments.stream().filter(Assessment::marksSubmitted).toList();
        Map<UUID, Assessment> byId = counted.stream().collect(Collectors.toMap(Assessment::getId, Function.identity()));
        Map<UUID, UUID> subjectOf = academics.classSubjectsOfYear(exam.getAcademicYearId()).stream()
                .collect(Collectors.toMap(AcademicsApi.ClassSubjectSummary::id, AcademicsApi.ClassSubjectSummary::subjectId));
        Map<Key, List<ResultCalculator.Mark>> markLists = new LinkedHashMap<>();
        if (!byId.isEmpty()) {
            for (StudentAssessment row : marks.findByAssessments(byId.keySet())) {
                if (!row.counts() || !enrollments.containsKey(row.getStudentId())) {
                    continue;
                }
                Assessment a = byId.get(row.getAssessment().getId());
                UUID subjectId = subjectOf.get(a.getClassSubjectId());
                if (subjectId == null) {
                    continue;
                }
                markLists.computeIfAbsent(new Key(row.getStudentId(), subjectId), k -> new ArrayList<>())
                        .add(new ResultCalculator.Mark(a.getAssessmentType().getId(), row.getMarksObtained(), a.getMaximumMarks(),
                                a.getWeightPercentage(), row.getCompetencyGrade()));
            }
        }

        // compute per student
        Map<UUID, Outcome> outcomes = new LinkedHashMap<>();
        Set<UUID> ungradedLevels = new HashSet<>();
        Map<UUID, Map<UUID, List<ResultCalculator.Mark>>> byStudent = new HashMap<>();
        markLists.forEach((k, v) -> byStudent.computeIfAbsent(k.studentId(), s -> new LinkedHashMap<>()).put(k.subjectId(), v));
        for (Map.Entry<UUID, Map<UUID, List<ResultCalculator.Mark>>> entry : byStudent.entrySet()) {
            StudentsApi.EnrollmentSummary enrollment = enrollments.get(entry.getKey());
            CoreApi.ClassSummary schoolClass = classes.get(enrollment.classId());
            UUID levelId = levelOfGrade.get(schoolClass.gradeLevelId());
            GradingSystem system = systems.get(levelId);
            if (system == null) {
                ungradedLevels.add(levelId);
                continue;
            }
            GradingScheme scheme = system.scheme();
            Map<UUID, BigDecimal> weights = weightsByLevel.getOrDefault(levelId, Map.of());
            Map<UUID, ResultCalculator.SubjectOutcome> subjectOutcomes = new LinkedHashMap<>();
            entry.getValue().forEach((subjectId, list) -> ResultCalculator.subject(scheme, weights, list)
                    .ifPresent(o -> subjectOutcomes.put(subjectId, o)));
            if (subjectOutcomes.isEmpty()) {
                continue;
            }
            outcomes.put(entry.getKey(), new Outcome(entry.getKey(), schoolClass.id(), schoolClass.gradeLevelId(), scheme,
                    subjectOutcomes, ResultCalculator.overall(scheme, List.copyOf(subjectOutcomes.values()))));
        }
        if (!ungradedLevels.isEmpty()) {
            warnings.add("Some students were skipped: their education level has no grading system (Examinations → Grading).");
        }

        // positions: subject and overall per class, overall per grade level
        Map<Key, Integer> subjectPositions = new HashMap<>();
        Map<UUID, Integer> classPositions = new HashMap<>();
        Map<UUID, Integer> gradePositions = new HashMap<>();
        Map<UUID, List<Outcome>> byClass = outcomes.values().stream().collect(Collectors.groupingBy(Outcome::classId));
        Map<UUID, List<Outcome>> byGrade = outcomes.values().stream().collect(Collectors.groupingBy(Outcome::gradeLevelId));
        for (List<Outcome> group : byClass.values()) {
            if (!ranks(group.getFirst().scheme())) {
                continue;
            }
            classPositions.putAll(Positions.rank(group.stream().filter(o -> o.overall().average() != null)
                    .collect(Collectors.toMap(Outcome::studentId, o -> o.overall().average()))));
            Set<UUID> subjectIds = group.stream().flatMap(o -> o.subjects().keySet().stream()).collect(Collectors.toSet());
            for (UUID subjectId : subjectIds) {
                Map<UUID, BigDecimal> scores = new HashMap<>();
                group.forEach(o -> {
                    ResultCalculator.SubjectOutcome s = o.subjects().get(subjectId);
                    if (s != null && s.percentage() != null) {
                        scores.put(o.studentId(), s.percentage());
                    }
                });
                Positions.rank(scores).forEach((studentId, position) -> subjectPositions.put(new Key(studentId, subjectId), position));
            }
        }
        for (List<Outcome> group : byGrade.values()) {
            if (ranks(group.getFirst().scheme())) {
                gradePositions.putAll(Positions.rank(group.stream().filter(o -> o.overall().average() != null)
                        .collect(Collectors.toMap(Outcome::studentId, o -> o.overall().average()))));
            }
        }

        // attendance in the term so far
        LocalDate today = LocalDate.now(clock);
        LocalDate to = term.endDate() != null && term.endDate().isBefore(today) ? term.endDate() : today;
        Map<UUID, StudentsApi.AttendanceCount> attendance = students.attendanceCounts(outcomes.keySet(), term.startDate(), to);

        // store: update rows in place, add new ones, remove rows that no longer have marks
        OffsetDateTime now = OffsetDateTime.now(clock);
        Map<Key, StudentResult> existingResults = results.findByExaminationId(examinationId).stream()
                .collect(Collectors.toMap(r -> new Key(r.getStudentId(), r.getSubjectId()), Function.identity()));
        List<StudentResult> toSave = new ArrayList<>();
        int subjectResults = 0;
        for (Outcome o : outcomes.values()) {
            for (Map.Entry<UUID, ResultCalculator.SubjectOutcome> s : o.subjects().entrySet()) {
                Key key = new Key(o.studentId(), s.getKey());
                StudentResult result = existingResults.remove(key);
                if (result == null) {
                    result = new StudentResult(o.studentId(), examinationId, s.getKey());
                }
                result.computed(o.classId(), o.gradeLevelId(), s.getValue().percentage(), s.getValue().grade(),
                        s.getValue().points(), s.getValue().assessments(), subjectPositions.get(key), now);
                toSave.add(result);
                subjectResults++;
            }
        }
        results.deleteAll(existingResults.values());
        results.saveAll(toSave);

        Map<UUID, ReportCard> cards = existingCards.stream()
                .collect(Collectors.toMap(ReportCard::getStudentId, Function.identity()));
        Map<UUID, Long> classSizes = outcomes.values().stream().collect(Collectors.groupingBy(Outcome::classId, Collectors.counting()));
        Map<UUID, Long> gradeSizes = outcomes.values().stream().collect(Collectors.groupingBy(Outcome::gradeLevelId, Collectors.counting()));
        List<ReportCard> cardsToSave = new ArrayList<>();
        for (Outcome o : outcomes.values()) {
            ReportCard card = cards.remove(o.studentId());
            if (card == null) {
                card = new ReportCard(o.studentId(), examinationId);
            }
            StudentsApi.AttendanceCount days = attendance.getOrDefault(o.studentId(), new StudentsApi.AttendanceCount(0, 0));
            card.computed(new ReportCard.Values(o.classId(), o.gradeLevelId(), o.overall().average(), o.overall().grade(),
                    o.overall().totalPoints(), o.overall().division(), o.overall().subjects(), classPositions.get(o.studentId()),
                    classSizes.get(o.classId()).intValue(), gradePositions.get(o.studentId()),
                    gradeSizes.get(o.gradeLevelId()).intValue(), days.present(), days.absent()), now);
            cardsToSave.add(card);
        }
        reportCards.deleteAll(cards.values());
        reportCards.saveAll(cardsToSave);
        reportCards.flush();
        return new ResultResponses.ComputationResponse(outcomes.size(), subjectResults, cardsToSave.size(), byClass.size(), warnings);
    }

    private static boolean ranks(GradingScheme scheme) {
        return scheme.usesPositions() && !scheme.competency();
    }
}
