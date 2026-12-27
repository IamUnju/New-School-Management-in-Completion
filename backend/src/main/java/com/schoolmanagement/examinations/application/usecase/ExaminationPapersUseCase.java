package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.application.dto.request.AssessmentRequests;
import com.schoolmanagement.examinations.application.dto.response.AssessmentResponses;
import com.schoolmanagement.examinations.domain.model.Assessment;
import com.schoolmanagement.examinations.domain.model.AssessmentType;
import com.schoolmanagement.examinations.domain.model.Examination;
import com.schoolmanagement.examinations.domain.model.ExaminationSchedule;
import com.schoolmanagement.examinations.domain.model.ExaminationStatus;
import com.schoolmanagement.examinations.domain.model.ExaminationSubject;
import com.schoolmanagement.examinations.domain.repository.AssessmentRepository;
import com.schoolmanagement.examinations.domain.repository.AssessmentTypeRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationScheduleRepository;
import com.schoolmanagement.examinations.domain.repository.ExaminationSubjectRepository;
import com.schoolmanagement.examinations.domain.repository.StudentAssessmentRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The subjects of an examination (maximum and pass marks), the papers created from them for every class that
 * studies the subject, and the sitting schedule per class (no class or room sits two papers at once).
 */
@Service
public class ExaminationPapersUseCase {

    private final ExaminationRepository examinations;
    private final ExaminationSubjectRepository subjects;
    private final ExaminationScheduleRepository schedules;
    private final AssessmentRepository assessments;
    private final StudentAssessmentRepository marks;
    private final AssessmentTypeRepository types;
    private final AcademicsApi academics;
    private final CoreApi core;
    private final ExaminationAccess access;
    private final Clock clock;

    public ExaminationPapersUseCase(ExaminationRepository examinations, ExaminationSubjectRepository subjects,
                                    ExaminationScheduleRepository schedules, AssessmentRepository assessments,
                                    StudentAssessmentRepository marks, AssessmentTypeRepository types,
                                    AcademicsApi academics, CoreApi core, ExaminationAccess access, Clock clock) {
        this.examinations = examinations;
        this.subjects = subjects;
        this.schedules = schedules;
        this.assessments = assessments;
        this.marks = marks;
        this.types = types;
        this.academics = academics;
        this.core = core;
        this.access = access;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AssessmentResponses.ExaminationSubjectResponse> subjects(UUID examinationId) {
        Examination exam = require(examinationId);
        Map<UUID, UUID> subjectOf = subjectsOfClassSubjects(exam.getAcademicYearId());
        Map<UUID, Long> papers = assessments.findByExaminationId(examinationId).stream()
                .filter(a -> subjectOf.containsKey(a.getClassSubjectId()))
                .collect(Collectors.groupingBy(a -> subjectOf.get(a.getClassSubjectId()), Collectors.counting()));
        return subjects.findByExamination(examinationId).stream()
                .map(s -> {
                    Optional<AcademicsApi.SubjectSummary> subject = academics.findSubject(s.getSubjectId());
                    return new AssessmentResponses.ExaminationSubjectResponse(s.getId(), s.getSubjectId(),
                            subject.map(AcademicsApi.SubjectSummary::code).orElse(null),
                            subject.map(AcademicsApi.SubjectSummary::name).orElse(null), s.getMaximumMarks(), s.getPassMarks(),
                            papers.getOrDefault(s.getSubjectId(), 0L).intValue());
                })
                .sorted(Comparator.comparing(AssessmentResponses.ExaminationSubjectResponse::subjectName,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    /** Replaces the subject list; a subject whose papers already have marks cannot be removed. */
    @Transactional
    public List<AssessmentResponses.ExaminationSubjectResponse> replaceSubjects(UUID examinationId,
                                                                                AssessmentRequests.ExaminationSubjectsRequest request) {
        Examination exam = require(examinationId);
        requireBeforeMarking(exam);
        Map<UUID, AssessmentRequests.ExaminationSubjectEntry> wanted = new HashMap<>();
        for (AssessmentRequests.ExaminationSubjectEntry entry : request.subjects()) {
            academics.findSubject(entry.subjectId()).orElseThrow(() -> new ResourceNotFoundException("Subject", entry.subjectId()));
            if (wanted.put(entry.subjectId(), entry) != null) {
                throw new BusinessRuleViolationException("DUPLICATE_SUBJECT", "A subject appears twice.");
            }
        }
        List<Assessment> papers = assessments.findByExaminationId(examinationId);
        Map<UUID, UUID> subjectOf = subjectsOfClassSubjects(exam.getAcademicYearId());
        for (ExaminationSubject existing : subjects.findByExamination(examinationId)) {
            AssessmentRequests.ExaminationSubjectEntry entry = wanted.remove(existing.getSubjectId());
            List<Assessment> ofSubject = papers.stream()
                    .filter(p -> existing.getSubjectId().equals(subjectOf.get(p.getClassSubjectId()))).toList();
            if (entry == null) {
                if (ofSubject.stream().anyMatch(p -> marks.countByAssessment(p.getId()) > 0)) {
                    throw new BusinessRuleViolationException("SUBJECT_HAS_MARKS",
                            "A subject whose papers already have marks cannot be removed.");
                }
                assessments.deleteAll(ofSubject);
                subjects.delete(existing);
                continue;
            }
            existing.change(entry.maximumMarks(), entry.passMarks());
            for (Assessment paper : ofSubject) {
                if (!paper.marksSubmitted() && paper.getMaximumMarks().compareTo(entry.maximumMarks()) != 0) {
                    paper.update(paper.getAssessmentType(), new Assessment.Details(paper.getTitle(), paper.getInstructions(),
                            paper.getAssessmentDate(), paper.getDueDate(), entry.maximumMarks(), paper.getWeightPercentage(), false));
                }
            }
        }
        for (AssessmentRequests.ExaminationSubjectEntry entry : wanted.values()) {
            subjects.save(new ExaminationSubject(exam, entry.subjectId(), entry.maximumMarks(), entry.passMarks()));
        }
        subjects.flush();
        return subjects(examinationId);
    }

    /**
     * Creates the missing papers: one assessment per class subject (of the examination's year) whose subject is sat
     * in the examination. Re-running never duplicates a paper.
     */
    @Transactional
    public AssessmentResponses.PapersResponse generatePapers(UUID examinationId) {
        Examination exam = require(examinationId);
        requireBeforeMarking(exam);
        List<ExaminationSubject> examSubjects = subjects.findByExamination(examinationId);
        if (examSubjects.isEmpty()) {
            throw new BusinessRuleViolationException("NO_SUBJECTS", "Add the subjects of the examination first.");
        }
        AssessmentType type = paperType(exam);
        Map<UUID, ExaminationSubject> bySubject = examSubjects.stream()
                .collect(Collectors.toMap(ExaminationSubject::getSubjectId, Function.identity()));
        Set<UUID> existing = assessments.findByExaminationId(examinationId).stream()
                .map(Assessment::getClassSubjectId).collect(Collectors.toSet());
        List<AcademicsApi.ClassSubjectSummary> classSubjects = academics.classSubjectsOfYear(exam.getAcademicYearId()).stream()
                .filter(AcademicsApi.ClassSubjectSummary::active).toList();
        int created = 0;
        int already = 0;
        OffsetDateTime now = OffsetDateTime.now(clock);
        UUID employee = access.currentEmployeeId().orElse(null);
        UUID user = CurrentUser.userId();
        for (AcademicsApi.ClassSubjectSummary cs : classSubjects) {
            ExaminationSubject subject = bySubject.get(cs.subjectId());
            if (subject == null) {
                continue;
            }
            if (existing.contains(cs.id())) {
                already++;
                continue;
            }
            Assessment paper = new Assessment(cs.id(), exam.getTermId(), type, exam.getId(),
                    new Assessment.Details(exam.getName() + " – " + cs.subjectName(), null, exam.getStartDate(), null,
                            subject.getMaximumMarks(), null, false), employee, user, now);
            paper.publish();
            assessments.save(paper);
            created++;
        }
        Set<UUID> taught = classSubjects.stream().map(AcademicsApi.ClassSubjectSummary::subjectId).collect(Collectors.toSet());
        int notTaught = (int) examSubjects.stream().filter(s -> !taught.contains(s.getSubjectId())).count();
        return new AssessmentResponses.PapersResponse(created, already, notTaught);
    }

    /** The assessment type the papers count as: the examination's own, else the type with the examination type's code. */
    private AssessmentType paperType(Examination exam) {
        if (exam.getAssessmentTypeId() != null) {
            return types.findById(exam.getAssessmentTypeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Assessment type", exam.getAssessmentTypeId()));
        }
        AssessmentType type = types.findByCode(exam.getType().name())
                .orElseThrow(() -> new BusinessRuleViolationException("NO_ASSESSMENT_TYPE",
                        "There is no assessment type with code " + exam.getType().name()
                                + ". Load the grading defaults or add the type under Grading."));
        exam.linkAssessmentType(type.getId());
        return type;
    }

    // ---------------------------------------------------------------- schedule

    @Transactional(readOnly = true)
    public List<AssessmentResponses.ScheduleResponse> schedule(UUID examinationId, UUID classId) {
        Examination exam = require(examinationId);
        Map<UUID, String> classNames = core.classesOfYear(exam.getAcademicYearId()).stream()
                .collect(Collectors.toMap(CoreApi.ClassSummary::id, CoreApi.ClassSummary::name));
        Map<UUID, String> rooms = core.classrooms().stream()
                .collect(Collectors.toMap(CoreApi.ClassroomSummary::id, CoreApi.ClassroomSummary::name));
        Map<UUID, String> subjectNames = new HashMap<>();
        return schedules.findByExamination(examinationId).stream()
                .filter(s -> classId == null || s.getClassId().equals(classId))
                .map(s -> {
                    UUID subjectId = s.getExaminationSubject().getSubjectId();
                    String subjectName = subjectNames.computeIfAbsent(subjectId,
                            id -> academics.findSubject(id).map(AcademicsApi.SubjectSummary::name).orElse(null));
                    return new AssessmentResponses.ScheduleResponse(s.getId(), s.getExaminationSubject().getId(), subjectId,
                            subjectName, s.getClassId(), classNames.get(s.getClassId()), s.getDate(), s.getStartTime(),
                            s.getEndTime(), s.getClassroomId(), s.getClassroomId() == null ? null : rooms.get(s.getClassroomId()));
                })
                .toList();
    }

    @Transactional
    public AssessmentResponses.ScheduleResponse addSitting(UUID examinationId, AssessmentRequests.ScheduleRequest request) {
        Examination exam = require(examinationId);
        requireBeforeMarking(exam);
        ExaminationSubject subject = subjectOfExam(examinationId, request.examinationSubjectId());
        CoreApi.ClassSummary schoolClass = core.findClass(request.classId())
                .filter(c -> c.academicYearId().equals(exam.getAcademicYearId()))
                .orElseThrow(() -> new ResourceNotFoundException("Class", request.classId()));
        checkRoom(request.classroomId());
        List<ExaminationSchedule> all = schedules.findByExamination(examinationId);
        if (all.stream().anyMatch(s -> s.getExaminationSubject().equals(subject) && s.getClassId().equals(schoolClass.id()))) {
            throw new BusinessRuleViolationException("ALREADY_SCHEDULED", "This class already has a sitting for the subject.");
        }
        ExaminationSchedule sitting = new ExaminationSchedule(subject, schoolClass.id(), request.date(), request.startTime(),
                request.endTime(), request.classroomId());
        checkClashes(all, null, sitting);
        schedules.save(sitting);
        return schedule(examinationId, null).stream().filter(s -> s.id().equals(sitting.getId())).findFirst().orElseThrow();
    }

    @Transactional
    public AssessmentResponses.ScheduleResponse updateSitting(UUID examinationId, UUID scheduleId,
                                                              AssessmentRequests.ScheduleRequest request) {
        Examination exam = require(examinationId);
        requireBeforeMarking(exam);
        List<ExaminationSchedule> all = schedules.findByExamination(examinationId);
        ExaminationSchedule sitting = all.stream().filter(s -> s.getId().equals(scheduleId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Sitting", scheduleId));
        if (!sitting.getClassId().equals(request.classId()) || !sitting.getExaminationSubject().getId().equals(request.examinationSubjectId())) {
            throw new BusinessRuleViolationException("SITTING_FIXED", "Delete the sitting to change its class or subject.");
        }
        checkRoom(request.classroomId());
        sitting.change(request.date(), request.startTime(), request.endTime(), request.classroomId());
        checkClashes(all, sitting.getId(), sitting);
        return schedule(examinationId, null).stream().filter(s -> s.id().equals(scheduleId)).findFirst().orElseThrow();
    }

    @Transactional
    public void deleteSitting(UUID examinationId, UUID scheduleId) {
        Examination exam = require(examinationId);
        requireBeforeMarking(exam);
        ExaminationSchedule sitting = schedules.findByExamination(examinationId).stream()
                .filter(s -> s.getId().equals(scheduleId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Sitting", scheduleId));
        schedules.delete(sitting);
    }

    private void checkClashes(List<ExaminationSchedule> all, UUID ignoreId, ExaminationSchedule sitting) {
        for (ExaminationSchedule other : all) {
            if (other.getId().equals(ignoreId) || other == sitting
                    || !other.overlaps(sitting.getDate(), sitting.getStartTime(), sitting.getEndTime())) {
                continue;
            }
            if (other.getClassId().equals(sitting.getClassId())) {
                throw new BusinessRuleViolationException("CLASS_CLASH", "The class already sits another paper at that time.");
            }
            if (sitting.getClassroomId() != null && Objects.equals(other.getClassroomId(), sitting.getClassroomId())) {
                throw new BusinessRuleViolationException("ROOM_CLASH", "The room is already used by another class at that time.");
            }
        }
    }

    private void checkRoom(UUID classroomId) {
        if (classroomId != null && core.classrooms().stream().noneMatch(r -> r.id().equals(classroomId))) {
            throw new ResourceNotFoundException("Classroom", classroomId);
        }
    }

    private ExaminationSubject subjectOfExam(UUID examinationId, UUID examinationSubjectId) {
        return subjects.findByExamination(examinationId).stream().filter(s -> s.getId().equals(examinationSubjectId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Examination subject", examinationSubjectId));
    }

    /** Subject of every class subject of the year. */
    private Map<UUID, UUID> subjectsOfClassSubjects(UUID academicYearId) {
        return academics.classSubjectsOfYear(academicYearId).stream()
                .collect(Collectors.toMap(AcademicsApi.ClassSubjectSummary::id, AcademicsApi.ClassSubjectSummary::subjectId));
    }

    private static void requireBeforeMarking(Examination exam) {
        if (exam.getStatus().ordinal() >= ExaminationStatus.MARKING.ordinal()) {
            throw new BusinessRuleViolationException("EXAMINATION_LOCKED",
                    "Subjects, papers and the schedule can only change before marking starts.");
        }
    }

    private Examination require(UUID id) {
        return examinations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Examination", id));
    }

}
