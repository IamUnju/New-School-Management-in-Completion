package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.students.application.dto.response.AddressResponse;
import com.schoolmanagement.students.application.dto.response.EnrollmentResponse;
import com.schoolmanagement.students.application.dto.response.GuardianLinkResponse;
import com.schoolmanagement.students.application.dto.response.StudentListItem;
import com.schoolmanagement.students.application.dto.response.StudentProfileResponse;
import com.schoolmanagement.students.application.mapper.StudentsMapper;
import com.schoolmanagement.students.application.port.SchoolStructurePort;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import com.schoolmanagement.students.domain.model.StudentGuardian;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Builds composite responses that need class and year names from the core module. */
@Component
public class StudentViews {

    private final SchoolStructurePort structure;
    private final StudentsMapper mapper;

    StudentViews(SchoolStructurePort structure, StudentsMapper mapper) {
        this.structure = structure;
        this.mapper = mapper;
    }

    /** Per-request cache of class and year names. */
    public Names names() {
        return new Names();
    }

    public final class Names {
        private final Map<UUID, Optional<SchoolStructurePort.ClassInfo>> classes = new HashMap<>();
        private final Map<UUID, Optional<SchoolStructurePort.YearInfo>> years = new HashMap<>();

        public Optional<SchoolStructurePort.ClassInfo> classInfo(UUID classId) {
            if (classId == null) {
                return Optional.empty();
            }
            return classes.computeIfAbsent(classId, structure::findClass);
        }

        public String className(UUID classId) {
            return classInfo(classId).map(SchoolStructurePort.ClassInfo::name).orElse(null);
        }

        public String yearName(UUID yearId) {
            return years.computeIfAbsent(yearId, structure::findYear).map(SchoolStructurePort.YearInfo::name).orElse(null);
        }

        public void preloadYear(UUID academicYearId) {
            structure.classesOfYear(academicYearId).forEach(c -> classes.put(c.id(), Optional.of(c)));
        }
    }

    public EnrollmentResponse enrollment(StudentEnrollment e, Names names) {
        return new EnrollmentResponse(e.getId(), e.getAcademicYearId(), names.yearName(e.getAcademicYearId()),
                e.getClassId(), names.className(e.getClassId()), e.getCombinationId(), e.isBoarder(), e.getEnrollmentDate(), e.getStatus().name());
    }

    public List<GuardianLinkResponse> guardians(Student student) {
        return student.getGuardians().stream()
                .sorted(Comparator.comparing(StudentGuardian::isPrimaryContact).reversed()
                        .thenComparing(link -> link.getGuardian().getFirstName()))
                .map(mapper::toResponse).toList();
    }

    public StudentProfileResponse profile(Student s, StudentEnrollment current, Names names) {
        AddressResponse address = s.currentAddress().map(mapper::toResponse).orElse(null);
        return new StudentProfileResponse(s.getId(), s.getAdmissionNumber(), s.getFirstName(), s.getMiddleName(),
                s.getLastName(), s.fullName(), s.getGender() == null ? null : s.getGender().name(), s.getDateOfBirth(),
                s.getNationality(), s.getAdmissionDate(), s.getStatus().name(), s.getProfilePhoto() != null,
                s.getUserId() != null, s.getCreatedAt(), address,
                current == null ? null : enrollment(current, names), guardians(s));
    }

    public StudentListItem listItem(Student s, StudentEnrollment enrollment, Names names) {
        Optional<StudentGuardian> primary = s.primaryContact();
        return new StudentListItem(s.getId(), s.getAdmissionNumber(), s.getFirstName(), s.getMiddleName(),
                s.getLastName(), s.fullName(), s.getGender() == null ? null : s.getGender().name(), s.getDateOfBirth(),
                s.getStatus().name(), s.getProfilePhoto() != null,
                enrollment == null ? null : enrollment.getClassId(),
                enrollment == null ? null : names.className(enrollment.getClassId()),
                enrollment == null ? null : enrollment.getStatus().name(),
                enrollment == null ? null : enrollment.isBoarder(),
                primary.map(link -> link.getGuardian().fullName()).orElse(null),
                primary.map(link -> link.getGuardian().getPhone()).orElse(null));
    }
}
