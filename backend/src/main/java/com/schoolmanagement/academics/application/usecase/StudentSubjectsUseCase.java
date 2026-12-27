package com.schoolmanagement.academics.application.usecase;

import com.schoolmanagement.academics.application.dto.response.StudentSubjectsResponse;
import com.schoolmanagement.academics.domain.model.ClassSubject;
import com.schoolmanagement.academics.domain.model.StudentSubjectSelection;
import com.schoolmanagement.academics.domain.model.SubjectCombination;
import com.schoolmanagement.academics.domain.repository.ClassSubjectRepository;
import com.schoolmanagement.academics.domain.repository.StudentSubjectSelectionRepository;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The subjects of one student's enrollment: compulsory class subjects come from the curriculum, O-Level electives
 * are chosen per student (student_subject_selections) and A-Level students take a subject combination.
 */
@Service
public class StudentSubjectsUseCase {

    private final StudentsApi students;
    private final ClassSubjectRepository classSubjects;
    private final StudentSubjectSelectionRepository selections;
    private final ManageClassSubjectsUseCase classSubjectsUseCase;
    private final ManageCombinationsUseCase combinations;
    private final AcademicContext context;

    public StudentSubjectsUseCase(StudentsApi students, ClassSubjectRepository classSubjects,
                                  StudentSubjectSelectionRepository selections, ManageClassSubjectsUseCase classSubjectsUseCase,
                                  ManageCombinationsUseCase combinations, AcademicContext context) {
        this.students = students;
        this.classSubjects = classSubjects;
        this.selections = selections;
        this.classSubjectsUseCase = classSubjectsUseCase;
        this.combinations = combinations;
        this.context = context;
    }

    @Transactional(readOnly = true)
    public StudentSubjectsResponse get(UUID enrollmentId) {
        StudentsApi.EnrollmentSummary enrollment = requireEnrollment(enrollmentId);
        CoreApi.ClassSummary schoolClass = context.requireClass(enrollment.classId());
        String levelCode = levelCode(schoolClass);
        Set<String> compulsory = classSubjectsUseCase.compulsoryKeys();
        Set<UUID> chosen = selections.findForEnrollment(context.schoolId(), enrollmentId).stream()
                .map(sel -> sel.getClassSubject().getId()).collect(Collectors.toSet());
        Set<UUID> combinationSubjects = enrollment.combinationId() == null ? Set.of()
                : combinations.require(enrollment.combinationId()).getSubjects().stream()
                .map(cs -> cs.getSubject().getId()).collect(Collectors.toSet());
        List<StudentSubjectsResponse.Item> items = classSubjects
                .findForYear(context.schoolId(), enrollment.academicYearId(), schoolClass.id()).stream()
                .filter(ClassSubject::isActive)
                .map(cs -> {
                    boolean isCompulsory = compulsory.contains(ManageClassSubjectsUseCase.key(schoolClass.gradeLevelId(), cs.getSubject().getId()));
                    boolean selected = isCompulsory || chosen.contains(cs.getId()) || combinationSubjects.contains(cs.getSubject().getId());
                    return new StudentSubjectsResponse.Item(cs.getId(), cs.getSubject().getId(), cs.getSubject().getCode(),
                            cs.getSubject().getName(), isCompulsory, selected);
                }).toList();
        return new StudentSubjectsResponse(enrollmentId, schoolClass.id(), schoolClass.name(), levelCode,
                enrollment.combinationId(), items);
    }

    /** Replaces the student's elective choices; only non-compulsory subjects of their own class can be chosen. */
    @Transactional
    public StudentSubjectsResponse setElectives(UUID enrollmentId, Set<UUID> classSubjectIds) {
        StudentsApi.EnrollmentSummary enrollment = requireActive(enrollmentId);
        CoreApi.ClassSummary schoolClass = context.requireClass(enrollment.classId());
        Set<String> compulsory = classSubjectsUseCase.compulsoryKeys();
        Map<UUID, ClassSubject> ofClass = classSubjects.findForYear(context.schoolId(), enrollment.academicYearId(), schoolClass.id())
                .stream().collect(Collectors.toMap(ClassSubject::getId, Function.identity()));
        for (UUID id : classSubjectIds) {
            ClassSubject cs = ofClass.get(id);
            if (cs == null || !cs.isActive()) {
                throw new BusinessRuleViolationException("ELECTIVE_NOT_IN_CLASS", "A chosen subject is not taught in " + schoolClass.name() + ".");
            }
            if (compulsory.contains(ManageClassSubjectsUseCase.key(schoolClass.gradeLevelId(), cs.getSubject().getId()))) {
                throw new BusinessRuleViolationException("ELECTIVE_COMPULSORY", cs.getSubject().getName() + " is compulsory, not an elective.");
            }
        }
        List<StudentSubjectSelection> existing = selections.findForEnrollment(context.schoolId(), enrollmentId);
        existing.stream().filter(sel -> !classSubjectIds.contains(sel.getClassSubject().getId())).forEach(selections::delete);
        Set<UUID> kept = existing.stream().map(sel -> sel.getClassSubject().getId()).collect(Collectors.toSet());
        classSubjectIds.stream().filter(id -> !kept.contains(id))
                .forEach(id -> selections.save(new StudentSubjectSelection(enrollmentId, ofClass.get(id))));
        selections.flush();
        return get(enrollmentId);
    }

    /** Sets the A-Level combination: it must belong to the education level of the student's class. */
    @Transactional
    public StudentSubjectsResponse setCombination(UUID enrollmentId, UUID combinationId) {
        StudentsApi.EnrollmentSummary enrollment = requireActive(enrollmentId);
        if (combinationId != null) {
            SubjectCombination combination = combinations.require(combinationId);
            CoreApi.ClassSummary schoolClass = context.requireClass(enrollment.classId());
            UUID levelOfClass = context.requireGrade(schoolClass.gradeLevelId()).levelId();
            if (!combination.getLevelId().equals(levelOfClass)) {
                throw new BusinessRuleViolationException("COMBINATION_LEVEL",
                        combination.getCode() + " is not offered for " + schoolClass.name() + ".");
            }
        }
        students.assignCombination(enrollmentId, combinationId);
        return get(enrollmentId);
    }

    private String levelCode(CoreApi.ClassSummary schoolClass) {
        return context.requireGrade(schoolClass.gradeLevelId()).levelCode();
    }

    private StudentsApi.EnrollmentSummary requireEnrollment(UUID enrollmentId) {
        return students.findEnrollmentById(enrollmentId).orElseThrow(() -> new ResourceNotFoundException("Enrollment", enrollmentId));
    }

    private StudentsApi.EnrollmentSummary requireActive(UUID enrollmentId) {
        StudentsApi.EnrollmentSummary enrollment = requireEnrollment(enrollmentId);
        if (!"ACTIVE".equals(enrollment.status())) {
            throw new BusinessRuleViolationException("ENROLLMENT_CLOSED", "Subjects can only be changed for an active enrollment.");
        }
        return enrollment;
    }
}
