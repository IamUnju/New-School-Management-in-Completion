package com.schoolmanagement.reporting.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Dashboards of the school (administrator / head teacher), the accountant and HR. Cached in Redis for a short time,
 * so every record here is a plain value (no entities, no lazy collections).
 */
public final class DashboardResponses {

    private DashboardResponses() {
    }

    /** A labelled count (students per grade, staff per department ...). */
    public record CountRow(String label, long count) {
    }

    /** A labelled amount. */
    public record AmountRow(String label, BigDecimal amount, long count) {
    }

    public record DayAmount(LocalDate date, BigDecimal amount) {
    }

    /** @param rate present (PRESENT + LATE) as a percentage of present + absent; null when nobody was marked */
    public record DayAttendance(LocalDate date, long marked, long present, long late, long absent, BigDecimal rate) {
    }

    /** Billed / paid / percent paid for one grade level in a term. */
    public record GradeCollection(String gradeName, long students, BigDecimal billed, BigDecimal paid, BigDecimal balance,
                                  BigDecimal percentPaid) {
    }

    public record Upcoming(UUID id, String title, String type, OffsetDateTime start, String location) {
    }

    public record ClassAverage(String className, BigDecimal average, long students) {
    }

    // ------------------------------------------------------------------ school (administrator / head teacher)

    public record StudentStats(long active, long female, long male, long boarders, List<CountRow> byLevel,
                               List<CountRow> byGrade) {
    }

    public record FeeSummary(BigDecimal billed, BigDecimal paid, BigDecimal balance, BigDecimal percentPaid) {
    }

    public record StaffStats(long active, long teachers, long onLeaveToday) {
    }

    /** @param examinationName latest examination with published results (null when none) */
    public record ResultsSummary(String examinationName, BigDecimal average, List<ClassAverage> classes) {
    }

    public record SchoolDashboard(OffsetDateTime generatedAt, String currencyCode, String academicYearName, String termName,
                                  StudentStats students, DayAttendance attendanceToday, List<DayAttendance> attendanceTrend,
                                  FeeSummary termFees, BigDecimal collectedToday, BigDecimal collectedThisMonth,
                                  List<GradeCollection> feesByGrade, StaffStats staff, ResultsSummary latestResults,
                                  List<Upcoming> upcoming) {

        /** The same dashboard without money, for viewers who may not see fees (the cache is per school, not per user). */
        public SchoolDashboard withoutFees() {
            return new SchoolDashboard(generatedAt, currencyCode, academicYearName, termName, students, attendanceToday,
                    attendanceTrend, null, null, null, List.of(), staff, latestResults, upcoming);
        }
    }

    // ------------------------------------------------------------------ accountant

    /** Outstanding invoice balances by how long they are overdue (NOT_DUE, 1_30, 31_60, 61_90, OVER_90). */
    public record AgeingBucket(String bucket, BigDecimal amount, long invoices) {
    }

    public record CashPosition(BigDecimal cash, BigDecimal bank, BigDecimal mobile, BigDecimal total) {
    }

    public record FinanceDashboard(OffsetDateTime generatedAt, String currencyCode, String termName, BigDecimal collectedToday,
                                   BigDecimal collectedThisMonth, BigDecimal collectedThisTerm, FeeSummary termFees,
                                   BigDecimal outstanding, long debtors, List<DayAmount> dailyCollections,
                                   List<AmountRow> collectionsByMethod, List<GradeCollection> feesByGrade,
                                   List<AgeingBucket> ageing, CashPosition cash, BigDecimal expensesThisMonth) {
    }

    // ------------------------------------------------------------------ HR

    public record StaffAttendanceToday(long marked, long present, long late, long absent, long onLeave) {
    }

    public record ContractEnding(UUID employeeId, String employeeName, String contractType, LocalDate endDate) {
    }

    public record PayrollMonth(String periodName, LocalDate startDate, String status, long employees, BigDecimal gross,
                               BigDecimal deductions, BigDecimal net, BigDecimal employerContributions) {
    }

    public record HrDashboard(OffsetDateTime generatedAt, String currencyCode, long totalStaff, long teachers, long nonTeaching,
                              List<CountRow> byDepartment, List<CountRow> byStatus, List<CountRow> byGender,
                              StaffAttendanceToday attendanceToday, long onLeaveToday, long pendingLeaveRequests,
                              List<ContractEnding> contractsEnding, List<PayrollMonth> payroll) {

        /** The same dashboard without salary figures, for viewers who may not see payroll. */
        public HrDashboard withoutPayroll() {
            return new HrDashboard(generatedAt, currencyCode, totalStaff, teachers, nonTeaching, byDepartment, byStatus, byGender,
                    attendanceToday, onLeaveToday, pendingLeaveRequests, contractsEnding, List.of());
        }
    }
}
