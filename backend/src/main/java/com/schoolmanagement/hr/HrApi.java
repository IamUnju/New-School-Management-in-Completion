package com.schoolmanagement.hr;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Public API of the HR module. All methods work on the current school. */
public interface HrApi {

    Optional<EmployeeSummary> findEmployee(UUID employeeId);

    List<EmployeeSummary> findEmployees(Collection<UUID> employeeIds);

    /** Employees with a teacher profile (any status), ordered by name. */
    List<EmployeeSummary> teachers();

    /** The employee linked to a login account. */
    Optional<EmployeeSummary> findByUserId(UUID userId);

    /** Staff on the payroll (ACTIVE or ON_LEAVE) with payment details, by employee number. */
    List<PayrollEmployee> payrollEmployees();

    /**
     * Working days of APPROVED unpaid leave per employee within [from, to] (employees without unpaid leave are absent).
     */
    java.util.Map<UUID, Integer> unpaidLeaveDays(java.time.LocalDate from, java.time.LocalDate to);

    record PayrollEmployee(UUID id, String employeeNumber, String fullName, String phone, String departmentName,
                           String bankName, String bankAccountNumber, String tinNumber, String nssfNumber,
                           java.time.LocalDate employmentDate, String status, UUID userId) {
    }

    /**
     * @param teacher           has a teacher profile
     * @param maxPeriodsPerWeek timetable load limit (null = no limit)
     */
    record EmployeeSummary(UUID id, String employeeNumber, String fullName, String phone, String status, UUID userId,
                           boolean teacher, Integer maxPeriodsPerWeek, String specialization) {
        public boolean active() {
            return "ACTIVE".equals(status);
        }
    }
}
