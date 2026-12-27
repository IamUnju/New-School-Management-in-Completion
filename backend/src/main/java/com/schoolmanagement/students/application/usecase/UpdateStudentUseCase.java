package com.schoolmanagement.students.application.usecase;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.students.application.dto.request.AddressRequest;
import com.schoolmanagement.students.application.dto.request.ChangeStatusRequest;
import com.schoolmanagement.students.application.dto.request.LeaveSchoolRequest;
import com.schoolmanagement.students.application.dto.request.StudentDetailsRequest;
import com.schoolmanagement.students.application.dto.request.StudentPortalAccountRequest;
import com.schoolmanagement.students.application.dto.response.StudentProfileResponse;
import com.schoolmanagement.students.application.port.PortalAccountPort;
import com.schoolmanagement.students.domain.model.EnrollmentStatus;
import com.schoolmanagement.students.domain.model.Student;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import com.schoolmanagement.students.domain.model.StudentStatus;
import com.schoolmanagement.students.domain.model.StudentTransfer;
import com.schoolmanagement.students.domain.repository.StudentEnrollmentRepository;
import com.schoolmanagement.students.domain.repository.StudentTransferRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Student details, address, status (suspend/reinstate, leave the school) and the student portal account. */
@Service
public class UpdateStudentUseCase {

    private final StudentAccess access;
    private final StudentEnrollmentRepository enrollments;
    private final StudentTransferRepository transfers;
    private final PortalAccountPort portalAccounts;
    private final SearchStudentsUseCase search;
    private final Clock clock;

    public UpdateStudentUseCase(StudentAccess access, StudentEnrollmentRepository enrollments,
                                StudentTransferRepository transfers, PortalAccountPort portalAccounts,
                                SearchStudentsUseCase search, Clock clock) {
        this.access = access;
        this.enrollments = enrollments;
        this.transfers = transfers;
        this.portalAccounts = portalAccounts;
        this.search = search;
        this.clock = clock;
    }

    @Transactional
    public StudentProfileResponse updateDetails(UUID studentId, StudentDetailsRequest request) {
        Student student = access.require(studentId);
        student.updateDetails(AdmitStudentUseCase.details(request));
        if (request.admissionDate() != null) {
            student.changeAdmissionDate(request.admissionDate());
        }
        return search.profile(studentId);
    }

    @Transactional
    public StudentProfileResponse updateAddress(UUID studentId, AddressRequest request) {
        Student student = access.require(studentId);
        student.changeAddress(request.address(), request.region(), request.district(), request.ward());
        return search.profile(studentId);
    }

    @Transactional
    public StudentProfileResponse changeStatus(UUID studentId, ChangeStatusRequest request) {
        Student student = access.require(studentId);
        if (student.getStatus().hasLeft()) {
            throw new BusinessRuleViolationException("STUDENT_LEFT",
                    "The student has left the school; re-admit them by enrolling them in a class.");
        }
        student.changeStatus(StudentStatus.valueOf(request.status().name()));
        return search.profile(studentId);
    }

    /** Transferred to another school or dropped out: closes the active enrollment and records the move. */
    @Transactional
    public StudentProfileResponse leaveSchool(UUID studentId, LeaveSchoolRequest request) {
        Student student = access.require(studentId);
        if (student.getStatus().hasLeft()) {
            throw new BusinessRuleViolationException("STUDENT_LEFT", "The student has already left the school.");
        }
        LocalDate date = request.date() == null ? LocalDate.now(clock) : request.date();
        boolean transferred = request.outcome() == LeaveSchoolRequest.Outcome.TRANSFERRED_OUT;
        List<StudentEnrollment> active = enrollments.findActive(access.schoolId(), studentId);
        UUID fromClass = active.isEmpty() ? null : active.getFirst().getClassId();
        active.forEach(e -> e.close(transferred ? EnrollmentStatus.TRANSFERRED : EnrollmentStatus.WITHDRAWN));
        transfers.save(new StudentTransfer(student, fromClass, null, date,
                (transferred ? "Transferred out: " : "Dropped out: ") + request.reason()));
        student.changeStatus(transferred ? StudentStatus.TRANSFERRED_OUT : StudentStatus.DROPPED);
        return search.profile(studentId);
    }

    @Transactional
    public StudentProfileResponse createPortalAccount(UUID studentId, StudentPortalAccountRequest request) {
        Student student = access.require(studentId);
        if (student.getUserId() != null) {
            throw new BusinessRuleViolationException("PORTAL_ACCOUNT_EXISTS", "The student already has a portal account.");
        }
        String username = request.username() == null || request.username().isBlank()
                ? student.getAdmissionNumber().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "-")
                : request.username();
        student.linkUserAccount(portalAccounts.createStudentAccount(username, request.password(),
                student.getFirstName(), student.getLastName()));
        return search.profile(studentId);
    }
}
