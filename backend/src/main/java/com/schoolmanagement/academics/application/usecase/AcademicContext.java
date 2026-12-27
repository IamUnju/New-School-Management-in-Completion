package com.schoolmanagement.academics.application.usecase;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Core lookups shared by the academics use cases (school, years, classes, grade levels). */
@Component
public class AcademicContext {

    private final CoreApi core;

    AcademicContext(CoreApi core) {
        this.core = core;
    }

    public UUID schoolId() {
        return TenantContext.requireSchoolId();
    }

    public CoreApi.AcademicYearSummary requireYear(UUID yearId) {
        return core.findAcademicYear(yearId).orElseThrow(() -> new ResourceNotFoundException("Academic year", yearId));
    }

    public Optional<CoreApi.AcademicYearSummary> currentYear() {
        return core.currentAcademicYear();
    }

    public CoreApi.ClassSummary requireClass(UUID classId) {
        return core.findClass(classId).orElseThrow(() -> new ResourceNotFoundException("Class", classId));
    }

    public List<CoreApi.ClassSummary> classesOfYear(UUID yearId) {
        return core.classesOfYear(yearId);
    }

    public List<CoreApi.GradeLevelSummary> grades() {
        return core.gradeLevelsInOrder();
    }

    public CoreApi.GradeLevelSummary requireGrade(UUID gradeLevelId) {
        return core.findGradeLevel(gradeLevelId).orElseThrow(() -> new ResourceNotFoundException("Grade level", gradeLevelId));
    }

    /** Education level id → level code (PRE_PRIMARY, PRIMARY, O_LEVEL, A_LEVEL) of the school's grades. */
    public Map<UUID, String> levelCodes() {
        Map<UUID, String> codes = new HashMap<>();
        grades().forEach(g -> codes.put(g.levelId(), g.levelCode()));
        return codes;
    }

    public Optional<CoreApi.TermSummary> activeTerm() {
        return core.activeTerm();
    }

    public Optional<CoreApi.TermSummary> findTerm(UUID termId) {
        return core.findTerm(termId);
    }

    public Map<UUID, String> classNames(UUID yearId) {
        return classesOfYear(yearId).stream().collect(Collectors.toMap(CoreApi.ClassSummary::id, CoreApi.ClassSummary::name));
    }
}
