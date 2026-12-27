package com.schoolmanagement.reporting.application.port;

import com.schoolmanagement.reporting.application.dto.response.DashboardResponses;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Read-only queries on the reporting views (schema {@code reporting}). Every method is restricted to one school; the
 * school id is always passed explicitly because these queries are not covered by the Hibernate tenant filter.
 */
public interface DashboardReader {

    // ---- students

    /** Active students of the year (ACTIVE enrollment, ACTIVE student). */
    StudentCounts studentCounts(UUID schoolId, UUID academicYearId);

    record StudentCounts(long active, long female, long male, long boarders, List<DashboardResponses.CountRow> byLevel,
                         List<DashboardResponses.CountRow> byGrade) {
    }

    /** Attendance per day between the dates (days without any record are left out). */
    List<DashboardResponses.DayAttendance> attendanceByDay(UUID schoolId, LocalDate from, LocalDate to);

    // ---- fees

    /** Confirmed payments between the dates (inclusive), by day in the school time zone. */
    List<DashboardResponses.DayAmount> collectionsByDay(UUID schoolId, LocalDate from, LocalDate to);

    /** Confirmed payments between the dates, by payment method. */
    List<DashboardResponses.AmountRow> collectionsByMethod(UUID schoolId, LocalDate from, LocalDate to);

    /**
     * Billing per grade level of a term plus the year's annual invoices (no term), the same scope as
     * FinanceApi.getFeeStatus. Grade levels without invoices are left out.
     */
    List<DashboardResponses.GradeCollection> feesByGrade(UUID schoolId, UUID academicYearId, UUID termId);

    /** Outstanding balances by how long they are overdue on {@code today}. */
    List<DashboardResponses.AgeingBucket> ageing(UUID schoolId, LocalDate today);

    /** Students with a balance above zero. */
    long debtors(UUID schoolId);

    BigDecimal expensesPaid(UUID schoolId, LocalDate from, LocalDate to);

    // ---- results

    /** Class averages of the most recently published examination (null when nothing is published). */
    DashboardResponses.ResultsSummary latestPublishedResults(UUID schoolId);

    // ---- staff

    /** Staff who are ACTIVE or ON_LEAVE. */
    List<StaffRow> staff(UUID schoolId);

    record StaffRow(UUID employeeId, String departmentName, String status, String gender, boolean teacher) {
    }

    DashboardResponses.StaffAttendanceToday staffAttendance(UUID schoolId, LocalDate day);

    /** Employees with APPROVED leave covering the day. */
    long onLeave(UUID schoolId, LocalDate day);

    long pendingLeaveRequests(UUID schoolId);

    /** ACTIVE contracts ending between the dates, soonest first. */
    List<DashboardResponses.ContractEnding> contractsEnding(UUID schoolId, LocalDate from, LocalDate to);

    /** The latest payroll runs that are not cancelled, newest first. */
    List<DashboardResponses.PayrollMonth> payrollRuns(UUID schoolId, int limit);
}
