package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.numbering.NumberSequenceService;
import com.schoolmanagement.shared.numbering.SequenceType;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.application.dto.request.AddressRequest;
import com.schoolmanagement.students.application.dto.request.GuardianRequest;
import com.schoolmanagement.students.application.port.SchoolStructurePort;
import com.schoolmanagement.students.domain.model.Guardian;
import com.schoolmanagement.students.domain.model.Relationship;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import com.schoolmanagement.students.domain.model.StudentGuardian;
import com.schoolmanagement.students.domain.repository.StudentEnrollmentRepository;
import com.schoolmanagement.students.domain.repository.StudentRepository;
import com.schoolmanagement.students.domain.service.AdmissionNumbers;
import com.schoolmanagement.students.events.StudentAdmittedEvent;
import com.schoolmanagement.students.events.StudentEnrolledEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Admission shared by the admission form and the bulk import: admission number, student, address,
 * guardians (one primary contact), the first enrollment and the StudentAdmitted/StudentEnrolled events.
 * Runs in the caller's transaction.
 */
@Component
class AdmissionService {

    private final StudentRepository students;
    private final StudentEnrollmentRepository enrollments;
    private final GuardianResolver guardianResolver;
    private final SchoolStructurePort structure;
    private final NumberSequenceService numbers;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    AdmissionService(StudentRepository students, StudentEnrollmentRepository enrollments, GuardianResolver guardianResolver,
                     SchoolStructurePort structure, NumberSequenceService numbers, ApplicationEventPublisher events,
                     Clock clock) {
        this.students = students;
        this.enrollments = enrollments;
        this.guardianResolver = guardianResolver;
        this.structure = structure;
        this.numbers = numbers;
        this.events = events;
        this.clock = clock;
    }

    record GuardianSpec(UUID guardianId, GuardianRequest details, Relationship relationship, boolean primaryContact,
                        boolean feeResponsible) {
    }

    record Admission(Student.PersonalDetails details, LocalDate admissionDate, String admissionNumber, UUID classId,
                     boolean boarder, AddressRequest address, List<GuardianSpec> guardians) {
    }

    record Result(Student student, StudentEnrollment enrollment, int guardiansCreated, int guardiansReused) {
    }

    /** Validates the target class: it must exist, be active and belong to an open academic year. */
    SchoolStructurePort.ClassInfo requireOpenClass(UUID classId) {
        SchoolStructurePort.ClassInfo schoolClass = structure.findClass(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class", classId));
        if (!schoolClass.active()) {
            throw new BusinessRuleViolationException("CLASS_INACTIVE", schoolClass.name() + " is not active.");
        }
        SchoolStructurePort.YearInfo year = structure.findYear(schoolClass.academicYearId())
                .orElseThrow(() -> new ResourceNotFoundException("Academic year", schoolClass.academicYearId()));
        if (year.closed()) {
            throw new BusinessRuleViolationException("YEAR_CLOSED", "Academic year " + year.name() + " is closed.");
        }
        return schoolClass;
    }

    /** Rejects the class when it already holds {@code capacity} active students. */
    void requireCapacity(SchoolStructurePort.ClassInfo schoolClass, int extra) {
        if (schoolClass.capacity() == null) {
            return;
        }
        long enrolled = enrollments.findActiveInClass(TenantContext.requireSchoolId(), schoolClass.id()).size();
        if (enrolled + extra > schoolClass.capacity()) {
            throw new BusinessRuleViolationException("CLASS_FULL",
                    schoolClass.name() + " is full (" + schoolClass.capacity() + " students).");
        }
    }

    Result admit(Admission admission) {
        SchoolStructurePort.ClassInfo schoolClass = requireOpenClass(admission.classId());
        requireCapacity(schoolClass, 1);
        if (admission.guardians() == null || admission.guardians().isEmpty()) {
            throw new BusinessRuleViolationException("GUARDIAN_REQUIRED", "At least one guardian is required.");
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate admissionDate = admission.admissionDate() == null ? today : admission.admissionDate();
        if (admissionDate.isAfter(today.plusDays(60))) {
            throw new BusinessRuleViolationException("ADMISSION_DATE", "The admission date is too far in the future.");
        }
        Student student = new Student(admissionNumber(admission.admissionNumber(), admissionDate), admission.details(),
                admissionDate);
        student.assignId();
        if (admission.address() != null) {
            AddressRequest a = admission.address();
            student.changeAddress(a.address(), a.region(), a.district(), a.ward());
        }

        // primary contact first, so it receives the primary flag on the empty student
        List<GuardianSpec> ordered = new ArrayList<>(admission.guardians());
        ordered.sort(Comparator.comparing(GuardianSpec::primaryContact).reversed());
        boolean anyFeeResponsible = ordered.stream().anyMatch(GuardianSpec::feeResponsible);
        int created = 0;
        int reused = 0;
        List<UUID> seen = new ArrayList<>();
        for (int i = 0; i < ordered.size(); i++) {
            GuardianSpec spec = ordered.get(i);
            GuardianResolver.Resolved resolved = guardianResolver.resolve(spec.guardianId(), spec.details());
            Guardian guardian = resolved.guardian();
            if (seen.contains(guardian.getId())) {
                throw new BusinessRuleViolationException("GUARDIAN_DUPLICATE", guardian.fullName() + " is listed twice.");
            }
            seen.add(guardian.getId());
            if (resolved.created()) {
                created++;
            } else {
                reused++;
            }
            boolean feeResponsible = spec.feeResponsible() || (!anyFeeResponsible && i == 0);
            StudentGuardian link = student.linkGuardian(guardian, spec.relationship(), feeResponsible);
            link.assignId();
        }
        students.save(student);

        LocalDate enrollmentDate = admissionDate;
        StudentEnrollment enrollment = enrollments.save(new StudentEnrollment(student, schoolClass.academicYearId(),
                schoolClass.id(), admission.boarder(), enrollmentDate));
        UUID schoolId = TenantContext.requireSchoolId();
        events.publishEvent(new StudentAdmittedEvent(schoolId, student.getId(), student.getAdmissionNumber(), clock.instant()));
        events.publishEvent(new StudentEnrolledEvent(schoolId, student.getId(), enrollment.getId(),
                enrollment.getAcademicYearId(), enrollment.getClassId(), enrollment.isBoarder(), clock.instant()));
        return new Result(student, enrollment, created, reused);
    }

    private String admissionNumber(String requested, LocalDate admissionDate) {
        if (requested != null && !requested.isBlank()) {
            String number = requested.trim();
            if (students.existsByAdmissionNumberIgnoreCase(number)) {
                throw new BusinessRuleViolationException("ADMISSION_NUMBER_TAKEN",
                        "Admission number " + number + " is already used.");
            }
            return number;
        }
        int year = admissionDate.getYear();
        return numbers.nextFormatted(TenantContext.requireSchoolId(), SequenceType.ADMISSION, AdmissionNumbers.scope(year),
                AdmissionNumbers.prefix(structure.schoolCode(), year), 4);
    }
}
