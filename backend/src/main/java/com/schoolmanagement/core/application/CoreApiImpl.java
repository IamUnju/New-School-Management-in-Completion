package com.schoolmanagement.core.application;

import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.core.application.mapper.CoreMapper;
import com.schoolmanagement.core.domain.model.CalendarStatus;
import com.schoolmanagement.core.domain.repository.AcademicYearRepository;
import com.schoolmanagement.core.domain.repository.EducationLevelRepository;
import com.schoolmanagement.core.domain.repository.SchoolClassRepository;
import com.schoolmanagement.core.domain.repository.SchoolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class CoreApiImpl implements CoreApi {

    private final SchoolRepository schools;
    private final AcademicYearRepository years;
    private final EducationLevelRepository levels;
    private final SchoolClassRepository classes;
    private final CoreMapper mapper;
    private final com.schoolmanagement.core.domain.repository.ClassroomRepository classrooms;

    CoreApiImpl(SchoolRepository schools, AcademicYearRepository years, EducationLevelRepository levels,
                SchoolClassRepository classes, CoreMapper mapper,
                com.schoolmanagement.core.domain.repository.ClassroomRepository classrooms) {
        this.classrooms = classrooms;
        this.schools = schools;
        this.years = years;
        this.levels = levels;
        this.classes = classes;
        this.mapper = mapper;
    }

    @Override
    public Optional<SchoolSummary> findSchool(UUID schoolId) {
        return schools.findById(schoolId).map(mapper::toSummary);
    }

    @Override
    public List<UUID> activeSchoolIds() {
        return schools.findActiveIds();
    }

    @Override
    public Optional<AcademicYearSummary> currentAcademicYear() {
        return years.findByCurrentTrue().map(mapper::toSummary);
    }

    @Override
    public Optional<TermSummary> findTerm(UUID termId) {
        return years.findTerm(termId).map(mapper::toSummary);
    }

    @Override
    public Optional<TermSummary> activeTerm() {
        return years.findByCurrentTrue().flatMap(year -> year.getTerms().stream()
                .filter(term -> term.getStatus() == CalendarStatus.ACTIVE).findFirst()).map(mapper::toSummary);
    }

    @Override
    public List<TermSummary> termsOfYear(UUID academicYearId) {
        return years.findWithTerms(academicYearId).map(year -> year.getTerms().stream()
                .sorted(java.util.Comparator.comparingInt(t -> t.getTermNumber()))
                .map(mapper::toSummary).toList()).orElse(List.of());
    }

    @Override
    public List<AcademicYearSummary> academicYears() {
        return years.findAll().stream().map(mapper::toSummary)
                .sorted(java.util.Comparator.comparing(AcademicYearSummary::startDate).reversed()).toList();
    }

    @Override
    public Optional<GradeLevelSummary> findGradeLevel(UUID gradeLevelId) {
        return levels.findGradeLevel(gradeLevelId).map(mapper::toSummary);
    }

    @Override
    public List<EducationLevelSummary> educationLevels() {
        return levels.findAll().stream()
                .sorted(java.util.Comparator.comparingInt(l -> l.getSequenceNumber()))
                .map(l -> new EducationLevelSummary(l.getId(), l.getCode(), l.getName(), l.getSequenceNumber()))
                .toList();
    }

    @Override
    public List<GradeLevelSummary> gradeLevelsInOrder() {
        return levels.findAllGradeLevelsOrdered().stream().map(mapper::toSummary).toList();
    }

    @Override
    public Optional<ClassSummary> findClass(UUID classId) {
        return classes.findById(classId).map(mapper::toSummary);
    }

    @Override
    public Optional<AcademicYearSummary> findAcademicYear(UUID academicYearId) {
        return years.findById(academicYearId).map(mapper::toSummary);
    }

    @Override
    public List<ClassSummary> classesOfYear(UUID academicYearId) {
        return classes.search(academicYearId, null).stream().map(mapper::toSummary).toList();
    }

    @Override
    public List<ClassroomSummary> classrooms() {
        return classrooms.findAllByOrderByCodeAsc().stream().map(room -> new ClassroomSummary(room.getId(), room.getName(),
                room.getCode(), room.getRoomType().name(), room.getCapacity()))
                .toList();
    }
}
