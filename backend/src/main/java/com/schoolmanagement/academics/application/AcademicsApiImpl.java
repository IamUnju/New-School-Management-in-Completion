package com.schoolmanagement.academics.application;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.academics.application.mapper.AcademicsMapper;
import com.schoolmanagement.academics.application.usecase.ManageClassSubjectsUseCase;
import com.schoolmanagement.academics.domain.model.TeacherAssignment;
import com.schoolmanagement.academics.domain.repository.ClassSubjectRepository;
import com.schoolmanagement.academics.domain.repository.SubjectRepository;
import com.schoolmanagement.academics.domain.repository.TeacherAssignmentRepository;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class AcademicsApiImpl implements AcademicsApi {

    private final SubjectRepository subjects;
    private final ClassSubjectRepository classSubjects;
    private final TeacherAssignmentRepository assignments;
    private final AcademicsMapper mapper;

    AcademicsApiImpl(SubjectRepository subjects, ClassSubjectRepository classSubjects,
                     TeacherAssignmentRepository assignments, AcademicsMapper mapper) {
        this.subjects = subjects;
        this.classSubjects = classSubjects;
        this.assignments = assignments;
        this.mapper = mapper;
    }

    @Override
    public Optional<SubjectSummary> findSubject(UUID subjectId) {
        return subjects.findById(subjectId).map(mapper::toSummary);
    }

    @Override
    public List<ClassSubjectSummary> classSubjectsOfYear(UUID academicYearId) {
        return classSubjects.findForYear(TenantContext.requireSchoolId(), academicYearId, null).stream()
                .map(mapper::toSummary).toList();
    }

    @Override
    public Optional<ClassSubjectSummary> findClassSubject(UUID classSubjectId) {
        return classSubjects.findOne(TenantContext.requireSchoolId(), classSubjectId).map(mapper::toSummary);
    }

    @Override
    public Map<UUID, UUID> teachersOfClassSubjects(UUID academicYearId, UUID termId) {
        List<TeacherAssignment> active = assignments.search(TenantContext.requireSchoolId(), academicYearId, null, null, true);
        return ManageClassSubjectsUseCase.teachersFor(active, termId).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().getEmployeeId()));
    }

    @Override
    public boolean isTeacherOfClassSubject(UUID employeeId, UUID classSubjectId) {
        return assignments.isAssigned(employeeId, classSubjectId);
    }
}
