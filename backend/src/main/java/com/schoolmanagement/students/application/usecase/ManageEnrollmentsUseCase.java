package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.students.application.dto.request.EnrollRequest;
import com.schoolmanagement.students.application.dto.request.TransferRequest;
import com.schoolmanagement.students.application.dto.request.UpdateEnrollmentRequest;
import com.schoolmanagement.students.application.dto.response.EnrollmentResponse;
import com.schoolmanagement.students.application.dto.response.TransferResponse;
import com.schoolmanagement.students.application.port.SchoolStructurePort;
import com.schoolmanagement.students.domain.model.EnrollmentStatus;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import com.schoolmanagement.students.domain.model.StudentStatus;
import com.schoolmanagement.students.domain.model.StudentTransfer;
import com.schoolmanagement.students.domain.repository.StudentEnrollmentRepository;
import com.schoolmanagement.students.domain.repository.StudentTransferRepository;
import com.schoolmanagement.students.events.StudentEnrolledEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Enrollment history (one row per student per year, never overwritten), enrolling / re-admitting a student,
 * boarding changes and transfers between classes of the same year.
 */
@Service
public class ManageEnrollmentsUseCase {

    private final StudentAccess access;
    private final StudentEnrollmentRepository enrollments;
    private final StudentTransferRepository transfers;
    private final AdmissionService admission;
    private final SchoolStructurePort structure;
    private final StudentViews views;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ManageEnrollmentsUseCase(StudentAccess access, StudentEnrollmentRepository enrollments,
                                    StudentTransferRepository transfers, AdmissionService admission,
                                    SchoolStructurePort structure, StudentViews views, ApplicationEventPublisher events,
                                    Clock clock) {
        this.access = access;
        this.enrollments = enrollments;
        this.transfers = transfers;
        this.admission = admission;
        this.structure = structure;
        this.views = views;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> history(UUID studentId) {
        access.require(studentId);
        StudentViews.Names names = views.names();
        return enrollments.findHistory(access.schoolId(), studentId).stream().map(e -> views.enrollment(e, names)).toList();
    }

    @Transactional(readOnly = true)
    public List<TransferResponse> transfers(UUID studentId) {
        access.require(studentId);
        StudentViews.Names names = views.names();
        return transfers.findHistory(access.schoolId(), studentId).stream().map(t -> new TransferResponse(t.getId(),
                t.getFromClassId(), names.className(t.getFromClassId()), t.getToClassId(), names.className(t.getToClassId()),
                t.getTransferDate(), t.getReason(), t.leftSchool())).toList();
    }

    /**
     * Enrolls the student in a class. A student who left (or whose enrollment for that year was closed as
     * WITHDRAWN/TRANSFERRED) is re-admitted; a second active enrollment in the same year is refused.
     */
    @Transactional
    public List<EnrollmentResponse> enroll(UUID studentId, EnrollRequest request) {
        Student student = access.require(studentId);
        SchoolStructurePort.ClassInfo schoolClass = admission.requireOpenClass(request.classId());
        admission.requireCapacity(schoolClass, 1);
        if (student.getStatus() == StudentStatus.GRADUATED) {
            throw new BusinessRuleViolationException("STUDENT_GRADUATED", student.fullName() + " has graduated.");
        }
        boolean activeInOtherYear = enrollments.findActive(access.schoolId(), studentId).stream()
                .anyMatch(e -> !e.getAcademicYearId().equals(schoolClass.academicYearId()));
        if (activeInOtherYear) {
            throw new BusinessRuleViolationException("ACTIVE_ENROLLMENT_EXISTS",
                    "The student is still actively enrolled in another year; promote or close that enrollment first.");
        }
        Optional<StudentEnrollment> existing = enrollments.findForYear(access.schoolId(), studentId, schoolClass.academicYearId());
        StudentEnrollment enrollment;
        if (existing.isPresent()) {
            enrollment = existing.get();
            if (enrollment.isActive()) {
                throw new BusinessRuleViolationException("ALREADY_ENROLLED",
                        "The student is already enrolled this year; use a transfer to change class.");
            }
            if (enrollment.getStatus() != EnrollmentStatus.WITHDRAWN && enrollment.getStatus() != EnrollmentStatus.TRANSFERRED) {
                throw new BusinessRuleViolationException("ENROLLMENT_CLOSED",
                        "This year's enrollment was closed by promotion and cannot be reopened.");
            }
            enrollment.reopen();
            if (!enrollment.getClassId().equals(schoolClass.id())) {
                enrollment.moveToClass(schoolClass.id());
            }
            enrollment.changeBoarding(request.isBoarder());
        } else {
            LocalDate date = request.enrollmentDate() == null ? LocalDate.now(clock) : request.enrollmentDate();
            enrollment = enrollments.save(new StudentEnrollment(student, schoolClass.academicYearId(), schoolClass.id(),
                    request.isBoarder(), date));
        }
        student.changeStatus(StudentStatus.ACTIVE);
        events.publishEvent(new StudentEnrolledEvent(access.schoolId(), studentId, enrollment.getId(),
                enrollment.getAcademicYearId(), enrollment.getClassId(), enrollment.isBoarder(), clock.instant()));
        return history(studentId);
    }

    @Transactional
    public List<EnrollmentResponse> update(UUID studentId, UUID enrollmentId, UpdateEnrollmentRequest request) {
        access.require(studentId);
        StudentEnrollment enrollment = enrollments.findHistory(access.schoolId(), studentId).stream()
                .filter(e -> e.getId().equals(enrollmentId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment", enrollmentId));
        enrollment.changeBoarding(request.boarder());
        return history(studentId);
    }

    /** Moves the student to another class of the same academic year and records the transfer. */
    @Transactional
    public List<TransferResponse> transfer(UUID studentId, TransferRequest request) {
        Student student = access.require(studentId);
        student.requireActive();
        SchoolStructurePort.ClassInfo target = admission.requireOpenClass(request.toClassId());
        StudentEnrollment enrollment = enrollments.findForYear(access.schoolId(), studentId, target.academicYearId())
                .filter(StudentEnrollment::isActive)
                .orElseThrow(() -> new BusinessRuleViolationException("NOT_ENROLLED_THIS_YEAR",
                        "The student has no active enrollment in the year of " + target.name() + "."));
        admission.requireCapacity(target, 1);
        UUID from = enrollment.getClassId();
        enrollment.moveToClass(target.id());
        LocalDate date = request.transferDate() == null ? LocalDate.now(clock) : request.transferDate();
        transfers.save(new StudentTransfer(student, from, target.id(), date, request.reason()));
        return transfers(studentId);
    }
}
