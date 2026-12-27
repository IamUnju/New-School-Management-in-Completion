package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.application.dto.request.AssessmentRequests;
import com.schoolmanagement.examinations.application.dto.response.AssessmentResponses;
import com.schoolmanagement.examinations.domain.model.Assessment;
import com.schoolmanagement.examinations.domain.model.AssessmentType;
import com.schoolmanagement.examinations.domain.model.Examination;
import com.schoolmanagement.examinations.domain.model.ExaminationNumber;
import com.schoolmanagement.examinations.domain.model.MarkStatus;
import com.schoolmanagement.examinations.domain.model.StudentAssessment;
import com.schoolmanagement.examinations.domain.repository.AssessmentRepository;
import com.schoolmanagement.examinations.domain.repository.AssessmentTypeRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationNumberRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationRepository;
import com.schoolmanagement.examinations.domain.repository.StudentAssessmentRepository;
import com.schoolmanagement.examinations.domain.service.GradingScheme;
import com.schoolmanagement.examinations.events.MarksSubmittedEvent;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.shared.storage.StorageCategory;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Assessments of class subjects (assignments, tests, main-examination papers) and their mark sheets. Teachers work
 * only with their own class subjects; marks are saved as DRAFT and submitted for the whole sheet; marks of a
 * main-examination paper need an ACTIVE examination number.
 */
@Service
public class AssessmentsUseCase {

    /** Why a mark sheet cannot be changed (translated by the frontend). */
    public static final String LOCK_VIEW_ONLY = "VIEW_ONLY";
    public static final String LOCK_SUBMITTED = "SUBMITTED";
    public static final String LOCK_RESULTS_PUBLISHED = "RESULTS_PUBLISHED";

    private final AssessmentRepository assessments;
    private final StudentAssessmentRepository marks;
    private final AssessmentTypeRepository types;
    private final ExaminationRepository examinations;
    private final ExaminationNumberRepository numbers;
    private final AcademicsApi academics;
    private final CoreApi core;
    private final StudentsApi students;
    private final HrApi hr;
    private final ExaminationAccess access;
    private final GradingLookup grading;
    private final ExamFiles files;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public AssessmentsUseCase(AssessmentRepository assessments, StudentAssessmentRepository marks,
                              AssessmentTypeRepository types, ExaminationRepository examinations,
                              ExaminationNumberRepository numbers, AcademicsApi academics, CoreApi core,
                              StudentsApi students, HrApi hr, ExaminationAccess access, GradingLookup grading,
                              ExamFiles files, ApplicationEventPublisher events, Clock clock) {
        this.assessments = assessments;
        this.marks = marks;
        this.types = types;
        this.examinations = examinations;
        this.numbers = numbers;
        this.academics = academics;
        this.core = core;
        this.students = students;
        this.hr = hr;
        this.access = access;
        this.grading = grading;
        this.files = files;
        this.events = events;
        this.clock = clock;
    }

    /** Class subjects the signed-in user works with in the term (all of them for examination managers). */
    @Transactional(readOnly = true)
    public List<AssessmentResponses.TeachingSubject> teachingSubjects(UUID termId) {
        CoreApi.TermSummary term = core.findTerm(termId).orElseThrow(() -> new ResourceNotFoundException("Term", termId));
        Map<UUID, UUID> teachers = academics.teachersOfClassSubjects(term.academicYearId(), termId);
        Optional<UUID> me = access.currentEmployeeId();
        boolean manager = access.manager();
        List<CoreApi.ClassSummary> classes = core.classesOfYear(term.academicYearId());
        Map<UUID, Integer> classOrder = new HashMap<>();
        Map<UUID, String> classNames = new HashMap<>();
        for (int i = 0; i < classes.size(); i++) {
            classOrder.put(classes.get(i).id(), i);
            classNames.put(classes.get(i).id(), classes.get(i).name());
        }
        Map<UUID, String> teacherNames = hr.findEmployees(new HashSet<>(teachers.values())).stream()
                .collect(Collectors.toMap(HrApi.EmployeeSummary::id, HrApi.EmployeeSummary::fullName));
        return academics.classSubjectsOfYear(term.academicYearId()).stream()
                .filter(AcademicsApi.ClassSubjectSummary::active)
                .map(cs -> {
                    UUID teacher = teachers.get(cs.id());
                    boolean mine = me.isPresent() && me.get().equals(teacher);
                    return new AssessmentResponses.TeachingSubject(cs.id(), cs.classId(), classNames.get(cs.classId()),
                            cs.subjectId(), cs.subjectCode(), cs.subjectName(), teacher == null ? null : teacherNames.get(teacher),
                            mine);
                })
                .filter(t -> manager || t.mine())
                .sorted(Comparator.comparing((AssessmentResponses.TeachingSubject t) -> classOrder.getOrDefault(t.classId(), 999))
                        .thenComparing(AssessmentResponses.TeachingSubject::subjectName))
                .toList();
    }

    /** Assessments of the term for the class subjects the user works with (optionally one class or class subject). */
    @Transactional(readOnly = true)
    public List<AssessmentResponses.AssessmentResponse> list(UUID termId, UUID classId, UUID classSubjectId) {
        List<UUID> allowed = teachingSubjects(termId).stream()
                .filter(t -> classId == null || t.classId().equals(classId))
                .filter(t -> classSubjectId == null || t.classSubjectId().equals(classSubjectId))
                .map(AssessmentResponses.TeachingSubject::classSubjectId).toList();
        if (allowed.isEmpty()) {
            return List.of();
        }
        List<Assessment> found = assessments.findForClassSubjects(termId, allowed);
        return toResponses(found);
    }

    @Transactional(readOnly = true)
    public AssessmentResponses.AssessmentResponse get(UUID id) {
        return toResponses(List.of(require(id))).getFirst();
    }

    @Transactional
    public AssessmentResponses.AssessmentResponse create(AssessmentRequests.AssessmentRequest request) {
        AcademicsApi.ClassSubjectSummary cs = academics.findClassSubject(request.classSubjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Class subject", request.classSubjectId()));
        access.requireWork(cs.id());
        CoreApi.TermSummary term = core.findTerm(request.termId())
                .orElseThrow(() -> new ResourceNotFoundException("Term", request.termId()));
        if (!term.academicYearId().equals(cs.academicYearId())) {
            throw new BusinessRuleViolationException("TERM_YEAR_MISMATCH", "The term is not in the class subject's academic year.");
        }
        AssessmentType type = requireType(request.assessmentTypeId());
        if (type.isMainExamination()) {
            throw new BusinessRuleViolationException("USE_EXAMINATION_PAPERS",
                    "Main examination papers are created from the examination (Subjects and papers).");
        }
        Assessment assessment = new Assessment(cs.id(), term.id(), type, null, details(request),
                access.currentEmployeeId().orElse(null), CurrentUser.userId(), OffsetDateTime.now(clock));
        assessments.save(assessment);
        return toResponses(List.of(assessment)).getFirst();
    }

    @Transactional
    public AssessmentResponses.AssessmentResponse update(UUID id, AssessmentRequests.AssessmentRequest request) {
        Assessment assessment = require(id);
        access.requireWork(assessment.getClassSubjectId());
        if (!assessment.getClassSubjectId().equals(request.classSubjectId()) || !assessment.getTermId().equals(request.termId())) {
            throw new BusinessRuleViolationException("ASSESSMENT_PLACE_FIXED", "The class subject and term of an assessment cannot change.");
        }
        AssessmentType type = requireType(request.assessmentTypeId());
        if (!assessment.isExaminationPaper() && type.isMainExamination()) {
            throw new BusinessRuleViolationException("USE_EXAMINATION_PAPERS",
                    "Main examination papers are created from the examination (Subjects and papers).");
        }
        assessment.update(type, details(request));
        return toResponses(List.of(assessment)).getFirst();
    }

    @Transactional
    public void delete(UUID id) {
        Assessment assessment = require(id);
        access.requireWork(assessment.getClassSubjectId());
        if (marks.countByAssessment(id) > 0) {
            throw new BusinessRuleViolationException("ASSESSMENT_HAS_MARKS", "This assessment already has marks and cannot be deleted.");
        }
        files.deleteAfterCommit(assessment.getAttachmentKey());
        assessments.delete(assessment);
    }

    @Transactional
    public AssessmentResponses.AssessmentResponse publish(UUID id) {
        Assessment assessment = require(id);
        access.requireWork(assessment.getClassSubjectId());
        assessment.publish();
        return toResponses(List.of(assessment)).getFirst();
    }

    @Transactional
    public AssessmentResponses.AssessmentResponse close(UUID id) {
        Assessment assessment = require(id);
        access.requireWork(assessment.getClassSubjectId());
        assessment.close();
        return toResponses(List.of(assessment)).getFirst();
    }

    @Transactional
    public AssessmentResponses.AssessmentResponse uploadAttachment(UUID id, ExamFiles.IncomingFile file) {
        Assessment assessment = require(id);
        access.requireWork(assessment.getClassSubjectId());
        String previous = assessment.getAttachmentKey();
        String key = files.store(StorageCategory.ASSIGNMENT_ATTACHMENTS, file);
        assessment.attach(key, ExamFiles.cleanName(file.filename()));
        files.deleteAfterCommit(previous);
        return toResponses(List.of(assessment)).getFirst();
    }

    @Transactional(readOnly = true)
    public ExamFiles.FileDownload attachment(UUID id) {
        Assessment assessment = require(id);
        if (assessment.getAttachmentKey() == null) {
            throw new ResourceNotFoundException("Attachment", id);
        }
        return files.open(assessment.getAttachmentKey(), assessment.getAttachmentName());
    }

    @Transactional(readOnly = true)
    public ExamFiles.FileDownload submission(UUID id, UUID studentId) {
        Assessment assessment = require(id);
        access.requireWork(assessment.getClassSubjectId());
        StudentAssessment row = marks.findOne(id, studentId).filter(r -> r.getSubmissionKey() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", studentId));
        return files.open(row.getSubmissionKey(), row.getSubmissionName());
    }

    // ---------------------------------------------------------------- marks

    @Transactional(readOnly = true)
    public AssessmentResponses.MarkSheetResponse markSheet(UUID id) {
        Assessment assessment = require(id);
        AcademicsApi.ClassSubjectSummary cs = classSubject(assessment);
        Map<UUID, StudentAssessment> rows = marks.findByAssessment(id).stream()
                .collect(Collectors.toMap(StudentAssessment::getStudentId, Function.identity()));
        Set<UUID> studentIds = new LinkedHashSet<>(enrolled(cs.classId()));
        studentIds.addAll(rows.keySet());
        Map<UUID, String> examNumbers = activeNumbers(assessment);
        Optional<GradingScheme> scheme = grading.schemeForClass(cs.classId());
        boolean competency = scheme.map(GradingScheme::competency).orElse(false);
        List<AssessmentResponses.MarkRow> sheet = students.findStudents(studentIds).stream()
                .sorted(Comparator.comparing(StudentsApi.StudentSummary::fullName))
                .map(s -> {
                    StudentAssessment row = rows.get(s.id());
                    String number = examNumbers.get(s.id());
                    boolean eligible = !assessment.isExaminationPaper() || number != null;
                    return new AssessmentResponses.MarkRow(s.id(), s.admissionNumber(), s.fullName(), number, eligible,
                            row == null ? null : row.getStatus().name(), row == null ? null : row.getMarksObtained(),
                            row == null ? null : row.getCompetencyGrade(), row == null ? null : row.getTeacherComment(),
                            row == null ? null : row.getSubmissionName(), row == null ? null : row.getTurnedInAt());
                })
                .toList();
        String lock = lockReason(assessment);
        return new AssessmentResponses.MarkSheetResponse(toResponses(List.of(assessment)).getFirst(),
                competency ? "COMPETENCY" : "PERCENTAGE",
                competency ? scheme.get().bands().stream().map(GradingScheme.Band::grade).toList() : List.of(),
                lock == null, lock, sheet);
    }

    /** Saves draft marks (only the rows sent). */
    @Transactional
    public AssessmentResponses.MarkSheetResponse saveMarks(UUID id, AssessmentRequests.MarksRequest request) {
        Assessment assessment = require(id);
        AcademicsApi.ClassSubjectSummary cs = classSubject(assessment);
        access.requireWork(cs.id());
        requireEditable(assessment);
        Set<UUID> enrolled = new HashSet<>(enrolled(cs.classId()));
        Map<UUID, StudentAssessment> rows = marks.findByAssessment(id).stream()
                .collect(Collectors.toMap(StudentAssessment::getStudentId, Function.identity()));
        Map<UUID, String> examNumbers = activeNumbers(assessment);
        GradingScheme scheme = grading.schemeForClass(cs.classId()).orElse(null);
        boolean competency = scheme != null && scheme.competency();
        Set<UUID> seen = new HashSet<>();
        Map<UUID, String> names = students.findStudents(request.marks().stream().map(AssessmentRequests.MarkEntry::studentId).toList())
                .stream().collect(Collectors.toMap(StudentsApi.StudentSummary::id, StudentsApi.StudentSummary::fullName));
        UUID employee = access.currentEmployeeId().orElse(null);
        UUID user = CurrentUser.userId();
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<StudentAssessment> changed = new ArrayList<>();
        for (AssessmentRequests.MarkEntry entry : request.marks()) {
            if (!seen.add(entry.studentId())) {
                throw new BusinessRuleViolationException("DUPLICATE_STUDENT", "A student appears twice in the mark sheet.");
            }
            String name = names.getOrDefault(entry.studentId(), entry.studentId().toString());
            if (!enrolled.contains(entry.studentId()) && !rows.containsKey(entry.studentId())) {
                throw new BusinessRuleViolationException("STUDENT_NOT_IN_CLASS", name + " is not in this class.");
            }
            if (assessment.isExaminationPaper() && entry.status() != MarkStatus.EXEMPT && !examNumbers.containsKey(entry.studentId())
                    && (entry.status() != MarkStatus.DRAFT || entry.marks() != null || entry.competencyGrade() != null)) {
                throw new BusinessRuleViolationException("NO_EXAMINATION_NUMBER",
                        name + " has no active examination number: marks of main examination papers need one.");
            }
            if (competency) {
                if (entry.marks() != null) {
                    throw new BusinessRuleViolationException("USE_COMPETENCY", "This class is graded by competency: choose a grade, not marks.");
                }
                if (entry.competencyGrade() != null && !entry.competencyGrade().isBlank() && scheme.band(entry.competencyGrade()).isEmpty()) {
                    throw new BusinessRuleViolationException("INVALID_COMPETENCY", "Unknown competency grade " + entry.competencyGrade() + ".");
                }
            } else if (entry.competencyGrade() != null && !entry.competencyGrade().isBlank()) {
                throw new BusinessRuleViolationException("USE_MARKS", "This class is graded by marks, not competency grades.");
            }
            StudentAssessment row = rows.get(entry.studentId());
            if (row == null) {
                row = new StudentAssessment(assessment, entry.studentId(), now);
            }
            String grade = competency && entry.competencyGrade() != null && !entry.competencyGrade().isBlank()
                    ? scheme.band(entry.competencyGrade()).map(GradingScheme.Band::grade).orElse(null) : null;
            row.record(entry.status(), entry.marks(), grade, entry.comment(), employee, user, now);
            changed.add(row);
        }
        marks.saveAll(changed);
        marks.flush();
        return markSheet(id);
    }

    /** Submits the whole sheet: every (eligible) student needs a mark, or Absent / Exempt. */
    @Transactional
    public AssessmentResponses.MarkSheetResponse submit(UUID id) {
        Assessment assessment = require(id);
        AcademicsApi.ClassSubjectSummary cs = classSubject(assessment);
        access.requireWork(cs.id());
        requireEditable(assessment);
        Map<UUID, StudentAssessment> rows = marks.findByAssessment(id).stream()
                .collect(Collectors.toMap(StudentAssessment::getStudentId, Function.identity()));
        Map<UUID, String> examNumbers = activeNumbers(assessment);
        List<UUID> required = enrolled(cs.classId()).stream()
                .filter(s -> !assessment.isExaminationPaper() || examNumbers.containsKey(s)).toList();
        long missing = required.stream().filter(s -> {
            StudentAssessment row = rows.get(s);
            return row == null || (row.getStatus() == MarkStatus.DRAFT && !row.hasValue());
        }).count();
        if (missing > 0) {
            throw new BusinessRuleViolationException("MARKS_MISSING",
                    missing + " student(s) have no mark yet: enter a mark, or mark them Absent or Exempt.");
        }
        if (rows.isEmpty()) {
            throw new BusinessRuleViolationException("MARKS_MISSING", "There are no marks to submit.");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        int counted = 0;
        for (StudentAssessment row : rows.values()) {
            if (row.getStatus() == MarkStatus.DRAFT && !row.hasValue()) {
                continue;
            }
            row.submit(now);
            counted++;
        }
        UUID user = CurrentUser.userId();
        assessment.marksSubmitted(user, now);
        events.publishEvent(new MarksSubmittedEvent(TenantContext.requireSchoolId(), assessment.getId(),
                assessment.getClassSubjectId(), assessment.getTermId(), assessment.getExaminationId(), counted, user,
                clock.instant()));
        return markSheet(id);
    }

    /** Opens submitted marks again for correction (examination managers). */
    @Transactional
    public AssessmentResponses.MarkSheetResponse reopen(UUID id) {
        Assessment assessment = require(id);
        if (assessment.isExaminationPaper() && !examination(assessment).acceptsMarks()) {
            throw new BusinessRuleViolationException("RESULTS_PUBLISHED", "Results of this examination are published: marks are locked.");
        }
        assessment.reopenMarks();
        marks.findByAssessment(id).forEach(StudentAssessment::reopen);
        return markSheet(id);
    }

    // ---------------------------------------------------------------- helpers

    private String lockReason(Assessment assessment) {
        if (!access.canWork(assessment.getClassSubjectId())) {
            return LOCK_VIEW_ONLY;
        }
        if (assessment.isExaminationPaper() && !examination(assessment).acceptsMarks()) {
            return LOCK_RESULTS_PUBLISHED;
        }
        if (assessment.marksSubmitted()) {
            return LOCK_SUBMITTED;
        }
        return null;
    }

    private void requireEditable(Assessment assessment) {
        if (assessment.isExaminationPaper() && !examination(assessment).acceptsMarks()) {
            throw new BusinessRuleViolationException("RESULTS_PUBLISHED", "Results of this examination are published: marks are locked.");
        }
        if (assessment.marksSubmitted()) {
            throw new BusinessRuleViolationException("MARKS_SUBMITTED",
                    "The marks are submitted. Ask the academic office to reopen them for corrections.");
        }
    }

    private Examination examination(Assessment assessment) {
        return examinations.findById(assessment.getExaminationId())
                .orElseThrow(() -> new ResourceNotFoundException("Examination", assessment.getExaminationId()));
    }

    private Map<UUID, String> activeNumbers(Assessment assessment) {
        if (!assessment.isExaminationPaper()) {
            return Map.of();
        }
        return numbers.findByExaminationId(assessment.getExaminationId()).stream().filter(ExaminationNumber::isActive)
                .collect(Collectors.toMap(ExaminationNumber::getStudentId, ExaminationNumber::getNumber, (a, b) -> a));
    }

    private List<UUID> enrolled(UUID classId) {
        return students.activeEnrollmentsOfClass(classId).stream().map(StudentsApi.EnrollmentSummary::studentId).toList();
    }

    private AcademicsApi.ClassSubjectSummary classSubject(Assessment assessment) {
        return academics.findClassSubject(assessment.getClassSubjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Class subject", assessment.getClassSubjectId()));
    }

    private Assessment require(UUID id) {
        return assessments.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Assessment", id));
    }

    private AssessmentType requireType(UUID id) {
        return types.findById(id).orElseThrow(() -> new ResourceNotFoundException("Assessment type", id));
    }

    private static Assessment.Details details(AssessmentRequests.AssessmentRequest r) {
        return new Assessment.Details(r.title(), r.instructions(), r.assessmentDate(), r.dueDate(), r.maximumMarks(),
                r.weightPercentage(), r.acceptsSubmissions());
    }

    List<AssessmentResponses.AssessmentResponse> toResponses(Collection<Assessment> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<StudentAssessment>> byAssessment = marks.findByAssessments(list.stream().map(Assessment::getId).toList())
                .stream().collect(Collectors.groupingBy(m -> m.getAssessment().getId()));
        Map<UUID, AcademicsApi.ClassSubjectSummary> subjects = new HashMap<>();
        Map<UUID, String> classNames = new HashMap<>();
        List<AssessmentResponses.AssessmentResponse> out = new ArrayList<>();
        for (Assessment a : list) {
            AcademicsApi.ClassSubjectSummary cs = subjects.computeIfAbsent(a.getClassSubjectId(),
                    id -> academics.findClassSubject(id).orElse(null));
            String className = cs == null ? null : classNames.computeIfAbsent(cs.classId(),
                    c -> core.findClass(c).map(CoreApi.ClassSummary::name).orElse(null));
            List<StudentAssessment> rows = byAssessment.getOrDefault(a.getId(), List.of());
            int entered = (int) rows.stream().filter(r -> r.hasValue() || r.getStatus() == MarkStatus.ABSENT
                    || r.getStatus() == MarkStatus.EXEMPT).count();
            int submissions = (int) rows.stream().map(StudentAssessment::getSubmissionKey).filter(Objects::nonNull).count();
            out.add(new AssessmentResponses.AssessmentResponse(a.getId(), a.getClassSubjectId(), cs == null ? null : cs.classId(),
                    className, cs == null ? null : cs.subjectId(), cs == null ? null : cs.subjectName(), a.getTermId(),
                    a.getAssessmentType().getId(), a.getAssessmentType().getCode(), a.getAssessmentType().getName(),
                    a.getExaminationId(), a.getTitle(), a.getInstructions(), a.getAttachmentName(), a.getAssessmentDate(),
                    a.getDueDate(), a.getMaximumMarks(), a.getWeightPercentage(), a.getStatus().name(),
                    a.isAcceptsSubmissions(), a.marksSubmitted(), a.getMarksSubmittedAt(), entered, submissions,
                    a.getCreatedAt()));
        }
        return out;
    }
}
