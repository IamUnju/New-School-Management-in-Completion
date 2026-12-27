package com.schoolmanagement.students.application;

import com.schoolmanagement.shared.security.tenant.TenantContext;
import com.schoolmanagement.students.StudentsApi;
import com.schoolmanagement.students.application.mapper.StudentsMapper;
import com.schoolmanagement.students.domain.model.EnrollmentStatus;
import com.schoolmanagement.students.domain.repository.StudentEnrollmentRepository;
import com.schoolmanagement.students.domain.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class StudentsApiImpl implements StudentsApi {

    private final StudentRepository students;
    private final StudentEnrollmentRepository enrollments;
    private final StudentsMapper mapper;
    private final com.schoolmanagement.students.domain.repository.StudentAttendanceRepository attendance;

    StudentsApiImpl(StudentRepository students, StudentEnrollmentRepository enrollments, StudentsMapper mapper,
                    com.schoolmanagement.students.domain.repository.StudentAttendanceRepository attendance) {
        this.students = students;
        this.enrollments = enrollments;
        this.mapper = mapper;
        this.attendance = attendance;
    }

    @Override
    public Optional<StudentSummary> findStudentByUserId(UUID userId) {
        return students.findByUserId(userId).map(mapper::toSummary);
    }

    @Override
    public java.util.Map<UUID, AttendanceCount> attendanceCounts(java.util.Collection<UUID> studentIds,
                                                                 java.time.LocalDate from, java.time.LocalDate to) {
        java.util.Map<UUID, AttendanceCount> counts = new java.util.HashMap<>();
        if (studentIds.isEmpty() || from == null || to == null) {
            return counts;
        }
        for (Object[] row : attendance.countByStatus(TenantContext.requireSchoolId(), studentIds, from, to)) {
            UUID studentId = (UUID) row[0];
            var status = (com.schoolmanagement.students.domain.model.AttendanceStatus) row[1];
            int n = ((Number) row[2]).intValue();
            AttendanceCount current = counts.getOrDefault(studentId, new AttendanceCount(0, 0));
            counts.put(studentId, switch (status) {
                case PRESENT, LATE -> new AttendanceCount(current.present() + n, current.absent());
                case ABSENT -> new AttendanceCount(current.present(), current.absent() + n);
                case EXCUSED -> current;
            });
        }
        return counts;
    }

    @Override
    public Optional<StudentSummary> findStudent(UUID studentId) {
        return students.findById(studentId).map(mapper::toSummary);
    }

    @Override
    public List<StudentSummary> findStudents(java.util.Collection<UUID> studentIds) {
        if (studentIds.isEmpty()) {
            return List.of();
        }
        return students.findAllById(studentIds).stream().map(mapper::toSummary).toList();
    }

    @Override
    public List<StudentSummary> searchStudents(String text, int limit) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String like = "%" + text.trim().toLowerCase(java.util.Locale.ROOT) + "%";
        return students.searchByNameOrNumber(like, org.springframework.data.domain.PageRequest.of(0, Math.max(1, limit)))
                .stream().map(mapper::toSummary).toList();
    }

    @Override
    public Optional<EnrollmentSummary> findEnrollment(UUID studentId, UUID academicYearId) {
        return enrollments.findForYear(TenantContext.requireSchoolId(), studentId, academicYearId).map(mapper::toSummary);
    }

    @Override
    public List<EnrollmentSummary> activeEnrollments(UUID academicYearId) {
        return enrollments.findByYearAndStatus(TenantContext.requireSchoolId(), academicYearId, EnrollmentStatus.ACTIVE)
                .stream().map(mapper::toSummary).toList();
    }

    @Override
    public List<EnrollmentSummary> activeEnrollmentsOfClass(UUID classId) {
        return enrollments.findActiveInClass(TenantContext.requireSchoolId(), classId).stream().map(mapper::toSummary).toList();
    }

    @Override
    public Optional<EnrollmentSummary> findEnrollmentById(UUID enrollmentId) {
        return enrollments.findOne(TenantContext.requireSchoolId(), enrollmentId).map(mapper::toSummary);
    }

    @Override
    @Transactional
    public void assignCombination(UUID enrollmentId, UUID combinationId) {
        enrollments.findOne(TenantContext.requireSchoolId(), enrollmentId)
                .orElseThrow(() -> new com.schoolmanagement.shared.domain.ResourceNotFoundException("Enrollment", enrollmentId))
                .assignCombination(combinationId);
    }

    @Override
    public Optional<GuardianContact> primaryContact(UUID studentId) {
        return students.findWithGuardians(studentId).flatMap(s -> s.primaryContact().map(mapper::toContact));
    }

    @Override
    public java.util.Map<UUID, GuardianContact> primaryContacts(java.util.Collection<UUID> studentIds) {
        if (studentIds.isEmpty()) {
            return java.util.Map.of();
        }
        java.util.Map<UUID, GuardianContact> contacts = new java.util.HashMap<>();
        students.findAllWithGuardians(studentIds)
                .forEach(s -> s.primaryContact().ifPresent(g -> contacts.put(s.getId(), mapper.toContact(g))));
        return contacts;
    }

    @Override
    public List<UUID> studentIdsOfGuardianUser(UUID userId) {
        return students.findIdsByGuardianUser(userId);
    }
}
