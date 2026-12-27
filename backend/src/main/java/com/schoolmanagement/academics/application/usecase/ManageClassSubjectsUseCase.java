package com.schoolmanagement.academics.application.usecase;

import com.schoolmanagement.academics.application.dto.request.ClassSubjectRequest;
import com.schoolmanagement.academics.application.dto.request.GenerateClassSubjectsRequest;
import com.schoolmanagement.academics.application.dto.response.ClassSubjectResponse;
import com.schoolmanagement.academics.domain.model.ClassSubject;
import com.schoolmanagement.academics.domain.model.CombinationSubject;
import com.schoolmanagement.academics.domain.model.Curriculum;
import com.schoolmanagement.academics.domain.model.CurriculumSubject;
import com.schoolmanagement.academics.domain.model.Subject;
import com.schoolmanagement.academics.domain.model.TeacherAssignment;
import com.schoolmanagement.academics.domain.repository.ClassSubjectRepository;
import com.schoolmanagement.academics.domain.repository.CurriculumRepository;
import com.schoolmanagement.academics.domain.repository.StudentSubjectSelectionRepository;
import com.schoolmanagement.academics.domain.repository.SubjectCombinationRepository;
import com.schoolmanagement.academics.domain.repository.TeacherAssignmentRepository;
import com.schoolmanagement.academics.domain.service.TanzanianCurriculum;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Subjects taught to each class in a year, with their weekly load (the timetable's input). */
@Service
public class ManageClassSubjectsUseCase {

    private final ClassSubjectRepository classSubjects;
    private final CurriculumRepository curriculums;
    private final SubjectCombinationRepository combinations;
    private final TeacherAssignmentRepository assignments;
    private final StudentSubjectSelectionRepository selections;
    private final ManageSubjectsUseCase subjects;
    private final AcademicContext context;
    private final StudentsApi students;
    private final HrApi hr;

    public ManageClassSubjectsUseCase(ClassSubjectRepository classSubjects, CurriculumRepository curriculums,
                                      SubjectCombinationRepository combinations, TeacherAssignmentRepository assignments,
                                      StudentSubjectSelectionRepository selections, ManageSubjectsUseCase subjects,
                                      AcademicContext context, StudentsApi students, HrApi hr) {
        this.classSubjects = classSubjects;
        this.curriculums = curriculums;
        this.combinations = combinations;
        this.assignments = assignments;
        this.selections = selections;
        this.subjects = subjects;
        this.context = context;
        this.students = students;
        this.hr = hr;
    }

    @Transactional(readOnly = true)
    public List<ClassSubjectResponse> list(UUID academicYearId, UUID classId) {
        context.requireYear(academicYearId);
        List<ClassSubject> found = classSubjects.findForYear(context.schoolId(), academicYearId, classId);
        Map<UUID, String> classNames = context.classNames(academicYearId);
        Map<UUID, TeacherAssignment> teachers = currentTeachers(academicYearId, classId);
        Map<UUID, String> teacherNames = hr.findEmployees(teachers.values().stream().map(TeacherAssignment::getEmployeeId)
                .collect(Collectors.toSet())).stream().collect(Collectors.toMap(HrApi.EmployeeSummary::id, HrApi.EmployeeSummary::fullName));
        Set<String> compulsory = compulsoryKeys();
        Map<UUID, UUID> gradeOfClass = context.classesOfYear(academicYearId).stream()
                .collect(Collectors.toMap(CoreApi.ClassSummary::id, CoreApi.ClassSummary::gradeLevelId));
        return found.stream().sorted((a, b) -> {
            int byClass = classNames.getOrDefault(a.getClassId(), "").compareTo(classNames.getOrDefault(b.getClassId(), ""));
            return byClass != 0 ? byClass : a.getSubject().getName().compareTo(b.getSubject().getName());
        }).map(cs -> {
            TeacherAssignment teacher = teachers.get(cs.getId());
            boolean isCompulsory = compulsory.contains(key(gradeOfClass.get(cs.getClassId()), cs.getSubject().getId()));
            return respond(cs, classNames.get(cs.getClassId()), isCompulsory,
                    teacher == null ? null : teacher.getEmployeeId(),
                    teacher == null ? null : teacherNames.get(teacher.getEmployeeId()),
                    isCompulsory ? 0 : selections.countForClassSubject(cs.getId()));
        }).toList();
    }

    @Transactional
    public ClassSubjectResponse create(ClassSubjectRequest request) {
        if (request.classId() == null || request.subjectId() == null) {
            throw new BusinessRuleViolationException("CLASS_AND_SUBJECT_REQUIRED", "Choose a class and a subject.");
        }
        CoreApi.ClassSummary schoolClass = context.requireClass(request.classId());
        Subject subject = subjects.require(request.subjectId());
        if (!subject.isActive()) {
            throw new BusinessRuleViolationException("SUBJECT_INACTIVE", subject.getName() + " is not active.");
        }
        if (classSubjects.exists(schoolClass.id(), subject.getId(), schoolClass.academicYearId())) {
            throw new BusinessRuleViolationException("CLASS_SUBJECT_EXISTS", subject.getName() + " is already taught in " + schoolClass.name() + ".");
        }
        ClassSubject created = classSubjects.save(new ClassSubject(schoolClass.id(), subject, schoolClass.academicYearId(),
                request.periodsPerWeek(), request.doublePeriods() == null ? 0 : request.doublePeriods(), request.requiresRoomType()));
        return respond(created, schoolClass.name(), false, null, null, 0);
    }

    @Transactional
    public ClassSubjectResponse update(UUID id, ClassSubjectRequest request) {
        ClassSubject cs = require(id);
        cs.changeLoad(request.periodsPerWeek(), request.doublePeriods() == null ? 0 : request.doublePeriods(),
                request.requiresRoomType());
        if (request.active() != null) {
            cs.setActive(request.active());
        }
        return list(cs.getAcademicYearId(), cs.getClassId()).stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
    }

    /** Deletes a class subject nobody uses yet; otherwise it must be deactivated instead. */
    @Transactional
    public void delete(UUID id) {
        ClassSubject cs = require(id);
        boolean used = !assignments.search(context.schoolId(), cs.getAcademicYearId(), null, cs.getClassId(), false).stream()
                .filter(a -> a.getClassSubject().getId().equals(id)).toList().isEmpty()
                || selections.countForClassSubject(id) > 0;
        if (used) {
            throw new BusinessRuleViolationException("CLASS_SUBJECT_IN_USE",
                    "This subject has teachers or students linked to it; deactivate it instead.");
        }
        classSubjects.delete(cs);
    }

    /**
     * For every (chosen) class of the year: adds the curriculum's compulsory subjects of its grade level and, for
     * A-Level classes, the subjects of the combinations its students take. Existing class subjects are kept.
     */
    @Transactional
    public List<ClassSubjectResponse> generate(GenerateClassSubjectsRequest request) {
        context.requireYear(request.academicYearId());
        Map<UUID, String> levelCodes = context.levelCodes();
        Map<UUID, CoreApi.GradeLevelSummary> grades = context.grades().stream()
                .collect(Collectors.toMap(CoreApi.GradeLevelSummary::id, g -> g));
        List<Curriculum> all = curriculums.findAllByOrderByNameAsc().stream()
                .map(c -> curriculums.findDetailed(c.getId()).orElseThrow()).toList();
        Set<UUID> created = new HashSet<>();
        for (CoreApi.ClassSummary schoolClass : context.classesOfYear(request.academicYearId())) {
            if (request.classIds() != null && !request.classIds().isEmpty() && !request.classIds().contains(schoolClass.id())) {
                continue;
            }
            if (!"ACTIVE".equals(schoolClass.status())) {
                continue;
            }
            CoreApi.GradeLevelSummary grade = grades.get(schoolClass.gradeLevelId());
            String levelCode = levelCodes.get(grade.levelId());
            Set<Subject> wanted = new LinkedHashSet<>();
            all.forEach(c -> c.subjectsOfGrade(grade.id()).stream().filter(CurriculumSubject::isCompulsory)
                    .map(CurriculumSubject::getSubject).forEach(wanted::add));
            if ("A_LEVEL".equals(levelCode)) {
                Set<UUID> combinationIds = students.activeEnrollmentsOfClass(schoolClass.id()).stream()
                        .map(StudentsApi.EnrollmentSummary::combinationId).filter(Objects::nonNull).collect(Collectors.toSet());
                combinationIds.forEach(id -> combinations.findDetailed(id).ifPresent(combination ->
                        combination.getSubjects().stream().map(CombinationSubject::getSubject).forEach(wanted::add)));
            }
            for (Subject subject : wanted) {
                if (!subject.isActive() || classSubjects.exists(schoolClass.id(), subject.getId(), schoolClass.academicYearId())) {
                    continue;
                }
                var definition = TanzanianCurriculum.subject(subject.getCode());
                int periods = TanzanianCurriculum.periodsPerWeek(subject.getCode(), levelCode);
                int doubles = definition.map(TanzanianCurriculum.SubjectDefinition::doublePeriods).orElse(0);
                String room = definition.map(TanzanianCurriculum.SubjectDefinition::roomType).orElse(null);
                created.add(classSubjects.save(new ClassSubject(schoolClass.id(), subject, schoolClass.academicYearId(),
                        periods, Math.min(doubles, periods / 2), room)).getId());
            }
        }
        classSubjects.flush();
        return list(request.academicYearId(), null).stream().filter(r -> created.contains(r.id())).toList();
    }

    ClassSubject require(UUID id) {
        return classSubjects.findOne(context.schoolId(), id).orElseThrow(() -> new ResourceNotFoundException("Class subject", id));
    }

    /** "gradeLevelId:subjectId" of every compulsory curriculum subject. */
    Set<String> compulsoryKeys() {
        Set<String> keys = new HashSet<>();
        curriculums.findAllByOrderByNameAsc().forEach(c -> curriculums.findDetailed(c.getId()).orElseThrow().getSubjects().stream()
                .filter(CurriculumSubject::isCompulsory).forEach(cs -> keys.add(key(cs.getGradeLevelId(), cs.getSubject().getId()))));
        return keys;
    }

    static String key(UUID gradeLevelId, UUID subjectId) {
        return gradeLevelId + ":" + subjectId;
    }

    /** The current teacher per class subject: a term assignment for the active term beats a whole-year one. */
    Map<UUID, TeacherAssignment> currentTeachers(UUID academicYearId, UUID classId) {
        UUID activeTerm = context.activeTerm().filter(t -> t.academicYearId().equals(academicYearId))
                .map(CoreApi.TermSummary::id).orElse(null);
        return teachersFor(assignments.search(context.schoolId(), academicYearId, null, classId, true), activeTerm);
    }

    /** Whole-year assignments, overridden by assignments for {@code termId}; other terms are ignored. */
    public static Map<UUID, TeacherAssignment> teachersFor(List<TeacherAssignment> active, UUID termId) {
        Map<UUID, TeacherAssignment> result = new HashMap<>();
        active.stream().filter(a -> a.getTermId() == null).forEach(a -> result.put(a.getClassSubject().getId(), a));
        if (termId != null) {
            active.stream().filter(a -> termId.equals(a.getTermId())).forEach(a -> result.put(a.getClassSubject().getId(), a));
        }
        return result;
    }

    private static ClassSubjectResponse respond(ClassSubject cs, String className, boolean compulsory, UUID teacherId,
                                                String teacherName, long electiveStudents) {
        Subject s = cs.getSubject();
        return new ClassSubjectResponse(cs.getId(), cs.getClassId(), className, cs.getAcademicYearId(), s.getId(), s.getCode(),
                s.getName(), s.getCategory() == null ? null : s.getCategory().name(), cs.getPeriodsPerWeek(),
                cs.getDoublePeriods(), cs.getRequiresRoomType(), cs.isActive(), compulsory, teacherId, teacherName,
                electiveStudents);
    }
}
