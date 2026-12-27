package com.schoolmanagement.examinations.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.examinations.application.dto.response.AssessmentResponses;
import com.schoolmanagement.examinations.domain.model.Assessment;
import com.schoolmanagement.examinations.domain.model.AssessmentStatus;
import com.schoolmanagement.examinations.domain.model.StudentAssessment;
import com.schoolmanagement.examinations.domain.repository.AssessmentRepository;
import com.schoolmanagement.examinations.domain.repository.StudentAssessmentRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.storage.StorageCategory;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The student side of assignments: a signed-in student sees the published assessments of their own class this term
 * and turns in work online while an assignment is open (up to its due date). Marks show once they are submitted.
 */
@Service
public class StudentAssignmentsUseCase {

    private final AssessmentRepository assessments;
    private final StudentAssessmentRepository marks;
    private final StudentsApi students;
    private final AcademicsApi academics;
    private final CoreApi core;
    private final ExamFiles files;
    private final Clock clock;

    public StudentAssignmentsUseCase(AssessmentRepository assessments, StudentAssessmentRepository marks, StudentsApi students,
                                     AcademicsApi academics, CoreApi core, ExamFiles files, Clock clock) {
        this.assessments = assessments;
        this.marks = marks;
        this.students = students;
        this.academics = academics;
        this.core = core;
        this.files = files;
        this.clock = clock;
    }

    private record Me(StudentsApi.StudentSummary student, StudentsApi.EnrollmentSummary enrollment, CoreApi.TermSummary term) {
    }

    @Transactional(readOnly = true)
    public List<AssessmentResponses.StudentAssignment> myAssignments() {
        return assignmentsOf(me());
    }

    /**
     * The assignments of a student this term as a parent sees them (read-only). Ownership is checked by the caller;
     * a student without an active enrollment this term simply has none.
     */
    @Transactional(readOnly = true)
    public List<AssessmentResponses.StudentAssignment> assignmentsOfStudent(UUID studentId) {
        StudentsApi.StudentSummary student = students.findStudent(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student", studentId));
        return core.activeTerm()
                .flatMap(term -> students.findEnrollment(student.id(), term.academicYearId())
                        .filter(e -> "ACTIVE".equals(e.status()))
                        .map(e -> new Me(student, e, term)))
                .map(this::assignmentsOf)
                .orElse(List.of());
    }

    private List<AssessmentResponses.StudentAssignment> assignmentsOf(Me me) {
        Map<UUID, AcademicsApi.ClassSubjectSummary> subjects = academics.classSubjectsOfYear(me.enrollment().academicYearId())
                .stream().filter(cs -> cs.classId().equals(me.enrollment().classId()))
                .collect(Collectors.toMap(AcademicsApi.ClassSubjectSummary::id, Function.identity()));
        if (subjects.isEmpty()) {
            return List.of();
        }
        List<Assessment> visible = assessments.findForClassSubjects(me.term().id(), subjects.keySet()).stream()
                .filter(a -> a.getStatus() != AssessmentStatus.DRAFT && !a.isExaminationPaper()).toList();
        Map<UUID, StudentAssessment> mine = visible.isEmpty() ? Map.of()
                : marks.findByAssessments(visible.stream().map(Assessment::getId).toList()).stream()
                .filter(m -> m.getStudentId().equals(me.student().id()))
                .collect(Collectors.toMap(m -> m.getAssessment().getId(), Function.identity()));
        LocalDate today = LocalDate.now(clock);
        return visible.stream()
                .sorted(Comparator.comparing(Assessment::getDueDate, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(a -> {
                    StudentAssessment row = mine.get(a.getId());
                    boolean showMarks = a.marksSubmitted() && row != null;
                    return new AssessmentResponses.StudentAssignment(a.getId(),
                            subjects.get(a.getClassSubjectId()).subjectName(), a.getAssessmentType().getName(), a.getTitle(),
                            a.getInstructions(), a.getAttachmentName(), a.getAssessmentDate(), a.getDueDate(),
                            a.getMaximumMarks(), canTurnIn(a, today),
                            row == null ? null : row.getSubmissionName(), row == null ? null : row.getTurnedInAt(),
                            showMarks ? row.getMarksObtained() : null, showMarks ? row.getCompetencyGrade() : null,
                            showMarks ? row.getStatus().name() : null, showMarks ? row.getTeacherComment() : null);
                })
                .toList();
    }

    @Transactional
    public AssessmentResponses.StudentAssignment turnIn(UUID assessmentId, ExamFiles.IncomingFile file) {
        Me me = me();
        Assessment assessment = mine(me, assessmentId);
        if (!canTurnIn(assessment, LocalDate.now(clock))) {
            throw new BusinessRuleViolationException("SUBMISSION_CLOSED", "This assignment no longer accepts work.");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        StudentAssessment row = marks.findOne(assessmentId, me.student().id())
                .orElseGet(() -> new StudentAssessment(assessment, me.student().id(), now));
        if (assessment.marksSubmitted()) {
            throw new BusinessRuleViolationException("SUBMISSION_CLOSED", "Marks of this assignment are already submitted.");
        }
        String previous = row.getSubmissionKey();
        String key = files.store(StorageCategory.ASSIGNMENT_SUBMISSIONS, file);
        row.turnIn(key, ExamFiles.cleanName(file.filename()), now);
        marks.save(row);
        files.deleteAfterCommit(previous);
        return assignmentsOf(me).stream().filter(a -> a.assessmentId().equals(assessmentId)).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public ExamFiles.FileDownload attachment(UUID assessmentId) {
        Assessment assessment = mine(me(), assessmentId);
        if (assessment.getAttachmentKey() == null) {
            throw new ResourceNotFoundException("Attachment", assessmentId);
        }
        return files.open(assessment.getAttachmentKey(), assessment.getAttachmentName());
    }

    @Transactional(readOnly = true)
    public ExamFiles.FileDownload mySubmission(UUID assessmentId) {
        Me me = me();
        mine(me, assessmentId);
        StudentAssessment row = marks.findOne(assessmentId, me.student().id()).filter(r -> r.getSubmissionKey() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", assessmentId));
        return files.open(row.getSubmissionKey(), row.getSubmissionName());
    }

    private static boolean canTurnIn(Assessment a, LocalDate today) {
        return a.open() && !a.marksSubmitted() && (a.getDueDate() == null || !today.isAfter(a.getDueDate()));
    }

    /** The assessment, if it belongs to the student's class this year and is visible to students. */
    private Assessment mine(Me me, UUID assessmentId) {
        Assessment assessment = assessments.findDetailed(assessmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment", assessmentId));
        boolean ownClass = academics.findClassSubject(assessment.getClassSubjectId())
                .map(cs -> cs.classId().equals(me.enrollment().classId())).orElse(false);
        if (!ownClass || assessment.getStatus() == AssessmentStatus.DRAFT || assessment.isExaminationPaper()) {
            throw new ResourceNotFoundException("Assessment", assessmentId);
        }
        return assessment;
    }

    private Me me() {
        UUID userId = CurrentUser.userId();
        StudentsApi.StudentSummary student = students.findStudentByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("This account is not linked to a student."));
        CoreApi.TermSummary term = core.activeTerm()
                .orElseThrow(() -> new BusinessRuleViolationException("NO_ACTIVE_TERM", "There is no active term."));
        StudentsApi.EnrollmentSummary enrollment = students.findEnrollment(student.id(), term.academicYearId())
                .filter(e -> "ACTIVE".equals(e.status()))
                .orElseThrow(() -> new BusinessRuleViolationException("NOT_ENROLLED", "You are not enrolled this year."));
        return new Me(student, enrollment, term);
    }
}
