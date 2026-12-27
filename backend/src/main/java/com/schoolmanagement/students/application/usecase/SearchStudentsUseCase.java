package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import com.schoolmanagement.students.application.dto.response.StudentListItem;
import com.schoolmanagement.students.application.dto.response.StudentProfileResponse;
import com.schoolmanagement.students.application.port.SchoolStructurePort;
import com.schoolmanagement.students.domain.model.Gender;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import com.schoolmanagement.students.domain.model.StudentStatus;
import com.schoolmanagement.students.domain.repository.StudentEnrollmentRepository;
import com.schoolmanagement.students.domain.repository.StudentRepository;
import com.schoolmanagement.students.domain.repository.StudentSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Student list with search and filters, and the student profile. */
@Service
public class SearchStudentsUseCase {

    private static final Set<String> SORTABLE = Set.of("firstName", "lastName", "admissionNumber", "admissionDate",
            "createdAt", "dateOfBirth");
    private static final Sort DEFAULT_SORT = Sort.by("firstName", "lastName");

    private final StudentRepository students;
    private final StudentEnrollmentRepository enrollments;
    private final SchoolStructurePort structure;
    private final StudentAccess access;
    private final StudentViews views;

    public SearchStudentsUseCase(StudentRepository students, StudentEnrollmentRepository enrollments,
                                 SchoolStructurePort structure, StudentAccess access, StudentViews views) {
        this.students = students;
        this.enrollments = enrollments;
        this.structure = structure;
        this.access = access;
        this.views = views;
    }

    public record Filter(String query, UUID academicYearId, UUID classId, UUID gradeLevelId, StudentStatus status,
                         Gender gender) {
    }

    @Transactional(readOnly = true)
    public PageResponse<StudentListItem> search(Filter filter, Pageable pageable) {
        UUID yearId = filter.academicYearId();
        if (yearId == null && filter.classId() != null) {
            yearId = structure.findClass(filter.classId()).map(SchoolStructurePort.ClassInfo::academicYearId).orElse(null);
        }
        if (yearId == null) {
            yearId = structure.currentYear().map(SchoolStructurePort.YearInfo::id).orElse(null);
        }
        List<UUID> classIds = null;
        if (filter.classId() != null) {
            classIds = List.of(filter.classId());
        } else if (filter.gradeLevelId() != null && yearId != null) {
            classIds = structure.classesOfYear(yearId).stream()
                    .filter(c -> c.gradeLevelId().equals(filter.gradeLevelId())).map(SchoolStructurePort.ClassInfo::id).toList();
            if (classIds.isEmpty()) {
                classIds = List.of(new UUID(0, 0));
            }
        }
        Specification<Student> spec = (root, query, cb) -> cb.conjunction();
        for (Specification<Student> part : new Specification[]{
                StudentSpecifications.matches(filter.query()),
                StudentSpecifications.hasStatus(filter.status()),
                StudentSpecifications.hasGender(filter.gender()),
                classIds == null ? null : StudentSpecifications.enrolledIn(yearId, classIds, false)}) {
            if (part != null) {
                spec = spec.and(part);
            }
        }
        Page<Student> page = students.findAll(spec, PageRequests.of(pageable, SORTABLE, DEFAULT_SORT));
        List<UUID> ids = page.getContent().stream().map(Student::getId).toList();
        Map<UUID, Student> withGuardians = ids.isEmpty() ? Map.of()
                : students.findAllWithGuardians(ids).stream().collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<UUID, StudentEnrollment> enrollmentByStudent = ids.isEmpty() || yearId == null ? Map.of()
                : enrollments.findForStudents(access.schoolId(), ids, yearId).stream()
                .collect(Collectors.toMap(e -> e.getStudent().getId(), Function.identity()));
        StudentViews.Names names = views.names();
        if (yearId != null && !ids.isEmpty()) {
            names.preloadYear(yearId);
        }
        return PageResponse.from(page, s -> views.listItem(withGuardians.getOrDefault(s.getId(), s),
                enrollmentByStudent.get(s.getId()), names));
    }

    @Transactional(readOnly = true)
    public StudentProfileResponse profile(UUID studentId) {
        Student student = access.require(studentId);
        return views.profile(student, currentEnrollment(student), views.names());
    }

    /** The active enrollment (latest), else the enrollment of the current year, else the latest one. */
    StudentEnrollment currentEnrollment(Student student) {
        List<StudentEnrollment> history = enrollments.findHistory(access.schoolId(), student.getId());
        return history.stream().filter(StudentEnrollment::isActive).findFirst()
                .or(() -> structure.currentYear().flatMap(year -> history.stream()
                        .filter(e -> e.getAcademicYearId().equals(year.id())).findFirst()))
                .or(() -> history.stream().max(Comparator.comparing(StudentEnrollment::getEnrollmentDate)))
                .orElse(null);
    }
}
