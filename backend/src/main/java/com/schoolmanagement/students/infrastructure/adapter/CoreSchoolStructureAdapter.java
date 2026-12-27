package com.schoolmanagement.students.infrastructure.adapter;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.application.port.SchoolStructurePort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class CoreSchoolStructureAdapter implements SchoolStructurePort {

    private final CoreApi core;

    CoreSchoolStructureAdapter(CoreApi core) {
        this.core = core;
    }

    @Override
    public String schoolCode() {
        UUID schoolId = TenantContext.requireSchoolId();
        return core.findSchool(schoolId).map(CoreApi.SchoolSummary::code)
                .orElseThrow(() -> new IllegalStateException("School not found: " + schoolId));
    }

    @Override
    public Optional<YearInfo> currentYear() {
        return core.currentAcademicYear().map(CoreSchoolStructureAdapter::toInfo);
    }

    @Override
    public Optional<YearInfo> findYear(UUID academicYearId) {
        return core.findAcademicYear(academicYearId).map(CoreSchoolStructureAdapter::toInfo);
    }

    @Override
    public Optional<ClassInfo> findClass(UUID classId) {
        return core.findClass(classId).map(CoreSchoolStructureAdapter::toInfo);
    }

    @Override
    public List<ClassInfo> classesOfYear(UUID academicYearId) {
        return core.classesOfYear(academicYearId).stream().map(CoreSchoolStructureAdapter::toInfo).toList();
    }

    @Override
    public List<GradeInfo> gradesInOrder() {
        return core.gradeLevelsInOrder().stream()
                .map(g -> new GradeInfo(g.id(), g.name(), g.code(), g.sequenceNumber(), g.levelCode())).toList();
    }

    private static YearInfo toInfo(CoreApi.AcademicYearSummary y) {
        return new YearInfo(y.id(), y.name(), y.startDate(), y.endDate(), y.status(), y.current());
    }

    private static ClassInfo toInfo(CoreApi.ClassSummary c) {
        return new ClassInfo(c.id(), c.name(), c.academicYearId(), c.gradeLevelId(), c.streamId(), c.capacity(), c.status(), c.classTeacherId());
    }
}
