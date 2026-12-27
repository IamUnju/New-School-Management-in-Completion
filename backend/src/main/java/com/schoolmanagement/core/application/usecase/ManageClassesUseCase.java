package com.schoolmanagement.core.application.usecase;

import com.schoolmanagement.core.ClassTeacherDirectory;
import com.schoolmanagement.core.application.dto.request.ClassRequest;
import com.schoolmanagement.core.application.dto.request.UpdateClassRequest;
import com.schoolmanagement.core.application.dto.response.ClassResponse;
import com.schoolmanagement.core.application.mapper.CoreMapper;
import com.schoolmanagement.core.domain.model.AcademicYear;
import com.schoolmanagement.core.domain.model.GradeLevel;
import com.schoolmanagement.core.domain.model.SchoolClass;
import com.schoolmanagement.core.domain.model.Stream;
import com.schoolmanagement.core.domain.repository.AcademicYearRepository;
import com.schoolmanagement.core.domain.repository.EducationLevelRepository;
import com.schoolmanagement.core.domain.repository.SchoolClassRepository;
import com.schoolmanagement.core.domain.repository.StreamRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Classes per academic year: one per grade level and stream. */
@Service
public class ManageClassesUseCase {

    private final SchoolClassRepository classes;
    private final AcademicYearRepository years;
    private final EducationLevelRepository levels;
    private final StreamRepository streams;
    private final CoreMapper mapper;
    private final ClassTeacherDirectory teachers;

    public ManageClassesUseCase(SchoolClassRepository classes, AcademicYearRepository years,
                                EducationLevelRepository levels, StreamRepository streams, CoreMapper mapper,
                                ClassTeacherDirectory teachers) {
        this.classes = classes;
        this.years = years;
        this.levels = levels;
        this.streams = streams;
        this.mapper = mapper;
        this.teachers = teachers;
    }

    @Transactional(readOnly = true)
    public List<ClassResponse> list(UUID academicYearId, UUID gradeLevelId) {
        List<SchoolClass> found = classes.search(academicYearId, gradeLevelId);
        java.util.Map<UUID, String> names = teachers.names(found.stream().map(SchoolClass::getClassTeacherId)
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet()));
        return found.stream().map(c -> withTeacher(mapper.toResponse(c), names)).toList();
    }

    private ClassResponse withTeacher(ClassResponse response, java.util.Map<UUID, String> names) {
        return response.classTeacherId() == null ? response : new ClassResponse(response.id(), response.name(),
                response.academicYearId(), response.academicYearName(), response.gradeLevelId(), response.gradeLevelName(),
                response.gradeSequence(), response.streamId(), response.streamName(), response.capacity(),
                response.classTeacherId(), names.get(response.classTeacherId()), response.status());
    }

    private ClassResponse respond(SchoolClass schoolClass) {
        UUID teacherId = schoolClass.getClassTeacherId();
        return withTeacher(mapper.toResponse(schoolClass), teacherId == null ? java.util.Map.of() : teachers.names(List.of(teacherId)));
    }

    /** A class teacher must be an active staff member of this school. */
    private void requireTeacher(UUID employeeId) {
        if (employeeId == null) {
            return;
        }
        ClassTeacherDirectory.TeacherEntry teacher = teachers.findTeacher(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        if (!teacher.active()) {
            throw new BusinessRuleViolationException("TEACHER_INACTIVE", teacher.fullName() + " is not an active employee.");
        }
    }

    @Transactional
    public ClassResponse create(ClassRequest request) {
        AcademicYear year = years.findById(request.academicYearId())
                .orElseThrow(() -> new ResourceNotFoundException("Academic year", request.academicYearId()));
        GradeLevel grade = levels.findGradeLevel(request.gradeLevelId())
                .orElseThrow(() -> new ResourceNotFoundException("Grade level", request.gradeLevelId()));
        Stream stream = request.streamId() == null ? null : streams.findById(request.streamId())
                .orElseThrow(() -> new ResourceNotFoundException("Stream", request.streamId()));
        requireTeacher(request.classTeacherId());
        if (classes.existsFor(year.getId(), grade.getId(), request.streamId())) {
            throw new BusinessRuleViolationException("CLASS_EXISTS",
                    SchoolClass.defaultName(grade, stream) + " already exists in " + year.getName() + ".");
        }
        return respond(classes.save(new SchoolClass(year, grade, stream, request.name(), request.capacity(),
                request.classTeacherId())));
    }

    /** Creates every grade × stream class of a year that does not exist yet. */
    @Transactional
    public List<ClassResponse> generateForYear(UUID academicYearId, List<UUID> gradeLevelIds, List<UUID> streamIds) {
        AcademicYear year = years.findById(academicYearId)
                .orElseThrow(() -> new ResourceNotFoundException("Academic year", academicYearId));
        List<GradeLevel> grades = levels.findAllGradeLevelsOrdered().stream()
                .filter(g -> gradeLevelIds == null || gradeLevelIds.isEmpty() || gradeLevelIds.contains(g.getId())).toList();
        List<Stream> selectedStreams = streams.findAllByOrderByCodeAsc().stream()
                .filter(s -> streamIds == null || streamIds.isEmpty() || streamIds.contains(s.getId())).toList();
        List<ClassResponse> created = new ArrayList<>();
        for (GradeLevel grade : grades) {
            for (Stream stream : selectedStreams) {
                if (!classes.existsFor(year.getId(), grade.getId(), stream.getId())) {
                    created.add(mapper.toResponse(classes.save(new SchoolClass(year, grade, stream, null, null, null))));
                }
            }
        }
        return created;
    }

    @Transactional
    public ClassResponse update(UUID classId, UpdateClassRequest request) {
        SchoolClass schoolClass = classes.findById(classId).orElseThrow(() -> new ResourceNotFoundException("Class", classId));
        if (request.classTeacherId() != null && !request.classTeacherId().equals(schoolClass.getClassTeacherId())) {
            requireTeacher(request.classTeacherId());
        }
        schoolClass.update(request.name(), request.capacity(), request.classTeacherId());
        if (request.active()) {
            schoolClass.activate();
        } else {
            schoolClass.deactivate();
        }
        return respond(schoolClass);
    }
}
