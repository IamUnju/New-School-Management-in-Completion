package com.schoolmanagement.communications.application.usecase;

import com.schoolmanagement.communications.CommunicationsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Turns audiences into SMS recipients for the current school: parents = the primary contact of each actively enrolled
 * student of the current academic year (of a class or grade level when given); staff = active employees with a phone.
 * Students have no phone of their own, so STUDENTS reaches their parents. Recipients are de-duplicated by phone.
 */
@Component
public class AudienceRecipients {

    /** @param type ALL, PARENTS, STAFF, STUDENTS, CLASS or GRADE_LEVEL */
    public record Spec(String type, UUID classId, UUID gradeLevelId) {
    }

    private final StudentsApi students;
    private final CoreApi core;
    private final HrApi hr;

    AudienceRecipients(StudentsApi students, CoreApi core, HrApi hr) {
        this.students = students;
        this.core = core;
        this.hr = hr;
    }

    @Transactional(readOnly = true)
    public List<CommunicationsApi.Recipient> resolve(Collection<Spec> audiences) {
        Set<UUID> studentIds = new LinkedHashSet<>();
        boolean staff = false;
        UUID yearId = core.currentAcademicYear().map(CoreApi.AcademicYearSummary::id).orElse(null);
        for (Spec a : audiences) {
            switch (a.type()) {
                case "ALL" -> {
                    staff = true;
                    studentIds.addAll(allStudents(yearId));
                }
                case "STAFF" -> staff = true;
                case "PARENTS", "STUDENTS" -> studentIds.addAll(allStudents(yearId));
                case "CLASS" -> students.activeEnrollmentsOfClass(a.classId()).forEach(e -> studentIds.add(e.studentId()));
                case "GRADE_LEVEL" -> {
                    if (yearId != null) {
                        core.classesOfYear(yearId).stream().filter(c -> a.gradeLevelId().equals(c.gradeLevelId()))
                                .forEach(c -> students.activeEnrollmentsOfClass(c.id()).forEach(e -> studentIds.add(e.studentId())));
                    }
                }
                default -> throw new IllegalArgumentException("Unknown audience " + a.type());
            }
        }
        Map<String, CommunicationsApi.Recipient> byPhone = new LinkedHashMap<>();
        for (UUID studentId : studentIds) {
            students.primaryContact(studentId).filter(c -> c.phone() != null && !c.phone().isBlank())
                    .ifPresent(c -> byPhone.putIfAbsent(c.phone(), new CommunicationsApi.Recipient(c.userId(), c.phone(), c.fullName())));
        }
        if (staff) {
            for (HrApi.PayrollEmployee e : hr.payrollEmployees()) {
                if (e.phone() != null && !e.phone().isBlank()) {
                    byPhone.putIfAbsent(e.phone(), new CommunicationsApi.Recipient(e.userId(), e.phone(), e.fullName()));
                }
            }
        }
        return List.copyOf(byPhone.values());
    }

    private List<UUID> allStudents(UUID yearId) {
        return yearId == null ? List.of() : students.activeEnrollments(yearId).stream().map(StudentsApi.EnrollmentSummary::studentId).toList();
    }
}
