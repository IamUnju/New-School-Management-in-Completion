package com.schoolmanagement.academics.application.usecase;

import com.schoolmanagement.academics.application.dto.request.AssignTeacherRequest;
import com.schoolmanagement.academics.application.dto.response.TeacherAssignmentResponse;
import com.schoolmanagement.academics.application.dto.response.TeacherLoadResponse;
import com.schoolmanagement.academics.domain.model.ClassSubject;
import com.schoolmanagement.academics.domain.model.TeacherAssignment;
import com.schoolmanagement.academics.domain.repository.TeacherAssignmentRepository;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Which teacher teaches which class subject (one current teacher per class subject and term). */
@Service
public class TeacherAssignmentsUseCase {

    private final TeacherAssignmentRepository assignments;
    private final ManageClassSubjectsUseCase classSubjects;
    private final AcademicContext context;
    private final HrApi hr;
    private final Clock clock;

    public TeacherAssignmentsUseCase(TeacherAssignmentRepository assignments, ManageClassSubjectsUseCase classSubjects,
                                     AcademicContext context, HrApi hr, Clock clock) {
        this.assignments = assignments;
        this.classSubjects = classSubjects;
        this.context = context;
        this.hr = hr;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<TeacherAssignmentResponse> list(UUID academicYearId, UUID employeeId, UUID classId, boolean activeOnly) {
        context.requireYear(academicYearId);
        return respond(assignments.search(context.schoolId(), academicYearId, employeeId, classId, activeOnly), academicYearId);
    }

    /** Assigns a teacher, ending whoever taught that class subject in the same term (or whole year) before. */
    @Transactional
    public List<TeacherAssignmentResponse> assign(AssignTeacherRequest request) {
        ClassSubject cs = classSubjects.require(request.classSubjectId());
        HrApi.EmployeeSummary teacher = hr.findEmployee(request.employeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee", request.employeeId()));
        if (!teacher.teacher()) {
            throw new BusinessRuleViolationException("NOT_A_TEACHER", teacher.fullName() + " has no teacher profile.");
        }
        if (!teacher.active()) {
            throw new BusinessRuleViolationException("TEACHER_INACTIVE", teacher.fullName() + " is not an active employee.");
        }
        if (request.termId() != null) {
            CoreApi.TermSummary term = context.findTerm(request.termId())
                    .orElseThrow(() -> new ResourceNotFoundException("Term", request.termId()));
            if (!term.academicYearId().equals(cs.getAcademicYearId())) {
                throw new BusinessRuleViolationException("TERM_OTHER_YEAR", "The term belongs to another academic year.");
            }
        }
        TeacherAssignment target = null;
        for (TeacherAssignment existing : assignments.findForSlot(cs.getId(), request.termId())) {
            if (existing.getEmployeeId().equals(teacher.id())) {
                target = existing;
            } else if (existing.isActive()) {
                existing.end();
            }
        }
        if (target == null) {
            assignments.save(new TeacherAssignment(teacher.id(), cs, request.termId(), LocalDate.now(clock)));
        } else {
            target.reactivate();
        }
        assignments.flush();
        return list(cs.getAcademicYearId(), null, cs.getClassId(), true);
    }

    @Transactional
    public void end(UUID assignmentId) {
        assignments.findOne(context.schoolId(), assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher assignment", assignmentId)).end();
    }

    /** Every teacher with the weekly periods of their current assignments in the year. */
    @Transactional(readOnly = true)
    public List<TeacherLoadResponse> loads(UUID academicYearId) {
        context.requireYear(academicYearId);
        UUID activeTerm = context.activeTerm().filter(t -> t.academicYearId().equals(academicYearId))
                .map(CoreApi.TermSummary::id).orElse(null);
        Map<UUID, TeacherAssignment> current = ManageClassSubjectsUseCase.teachersFor(
                assignments.search(context.schoolId(), academicYearId, null, null, true), activeTerm);
        Map<UUID, int[]> load = new HashMap<>();
        current.values().stream().filter(a -> a.getClassSubject().isActive()).forEach(a -> {
            int[] totals = load.computeIfAbsent(a.getEmployeeId(), k -> new int[2]);
            totals[0] += a.getClassSubject().getPeriodsPerWeek();
            totals[1]++;
        });
        return hr.teachers().stream().map(t -> {
            int[] totals = load.getOrDefault(t.id(), new int[2]);
            return new TeacherLoadResponse(t.id(), t.employeeNumber(), t.fullName(), t.status(), t.specialization(),
                    t.maxPeriodsPerWeek(), totals[0], totals[1]);
        }).toList();
    }

    private List<TeacherAssignmentResponse> respond(Collection<TeacherAssignment> found, UUID academicYearId) {
        Map<UUID, String> classNames = context.classNames(academicYearId);
        Map<UUID, String> names = hr.findEmployees(found.stream().map(TeacherAssignment::getEmployeeId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(HrApi.EmployeeSummary::id, HrApi.EmployeeSummary::fullName));
        return found.stream().map(a -> {
            ClassSubject cs = a.getClassSubject();
            return new TeacherAssignmentResponse(a.getId(), a.getEmployeeId(), names.get(a.getEmployeeId()), cs.getId(),
                    cs.getClassId(), classNames.get(cs.getClassId()), cs.getSubject().getId(), cs.getSubject().getName(),
                    cs.getPeriodsPerWeek(), a.getTermId(), a.getAssignedDate(), a.getStatus().name());
        }).toList();
    }
}
