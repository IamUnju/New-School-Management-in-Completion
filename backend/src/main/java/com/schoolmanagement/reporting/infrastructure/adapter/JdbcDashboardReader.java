package com.schoolmanagement.reporting.infrastructure.adapter;

import com.schoolmanagement.reporting.application.dto.response.DashboardResponses;
import com.schoolmanagement.reporting.application.port.DashboardReader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Reads the {@code reporting.v_*} views with plain SQL. Every statement filters on {@code school_id} (the first
 * parameter): JdbcTemplate is not covered by the Hibernate tenant filter. Never writes.
 */
@Component
class JdbcDashboardReader implements DashboardReader {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final JdbcTemplate jdbc;

    JdbcDashboardReader(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ students

    @Override
    public StudentCounts studentCounts(UUID schoolId, UUID academicYearId) {
        String active = " from reporting.v_enrollments where school_id = ? and academic_year_id = ?"
                + " and enrollment_status = 'ACTIVE' and student_status = 'ACTIVE'";
        long[] totals = jdbc.queryForObject("""
                select count(*) as total,
                       count(*) filter (where gender = 'FEMALE') as female,
                       count(*) filter (where gender = 'MALE') as male,
                       count(*) filter (where is_boarder) as boarders
                """ + active, (rs, n) -> new long[]{rs.getLong("total"), rs.getLong("female"), rs.getLong("male"),
                rs.getLong("boarders")}, schoolId, academicYearId);
        List<DashboardResponses.CountRow> byLevel = jdbc.query(
                "select level_name as label, count(*) as total" + active + " group by level_name, level_sequence order by level_sequence",
                (rs, n) -> new DashboardResponses.CountRow(rs.getString("label"), rs.getLong("total")), schoolId, academicYearId);
        List<DashboardResponses.CountRow> byGrade = jdbc.query(
                "select grade_name as label, count(*) as total" + active
                        + " group by grade_name, level_sequence, grade_sequence order by level_sequence, grade_sequence",
                (rs, n) -> new DashboardResponses.CountRow(rs.getString("label"), rs.getLong("total")), schoolId, academicYearId);
        return new StudentCounts(totals[0], totals[1], totals[2], totals[3], byLevel, byGrade);
    }

    @Override
    public List<DashboardResponses.DayAttendance> attendanceByDay(UUID schoolId, LocalDate from, LocalDate to) {
        return jdbc.query("""
                select attendance_date, sum(marked) as marked, sum(present) as present, sum(late) as late, sum(absent) as absent
                from reporting.v_student_attendance_daily
                where school_id = ? and attendance_date between ? and ?
                group by attendance_date order by attendance_date
                """, (rs, n) -> {
            long present = rs.getLong("present");
            long late = rs.getLong("late");
            long absent = rs.getLong("absent");
            return new DashboardResponses.DayAttendance(rs.getDate("attendance_date").toLocalDate(), rs.getLong("marked"),
                    present, late, absent, percent(present + late, present + late + absent));
        }, schoolId, Date.valueOf(from), Date.valueOf(to));
    }

    // ------------------------------------------------------------------ fees

    @Override
    public List<DashboardResponses.DayAmount> collectionsByDay(UUID schoolId, LocalDate from, LocalDate to) {
        return jdbc.query("""
                select payment_day, sum(amount) as amount from reporting.v_payments
                where school_id = ? and status = 'CONFIRMED' and payment_day between ? and ?
                group by payment_day order by payment_day
                """, (rs, n) -> new DashboardResponses.DayAmount(rs.getDate("payment_day").toLocalDate(), money(rs, "amount")),
                schoolId, Date.valueOf(from), Date.valueOf(to));
    }

    @Override
    public List<DashboardResponses.AmountRow> collectionsByMethod(UUID schoolId, LocalDate from, LocalDate to) {
        return jdbc.query("""
                select method_name, sum(amount) as amount, count(*) as payments from reporting.v_payments
                where school_id = ? and status = 'CONFIRMED' and payment_day between ? and ?
                group by method_name order by sum(amount) desc
                """, (rs, n) -> new DashboardResponses.AmountRow(rs.getString("method_name"), money(rs, "amount"),
                rs.getLong("payments")), schoolId, Date.valueOf(from), Date.valueOf(to));
    }

    @Override
    public List<DashboardResponses.GradeCollection> feesByGrade(UUID schoolId, UUID academicYearId, UUID termId) {
        return jdbc.query("""
                select coalesce(grade_name, '—') as grade_name, count(distinct student_id) as students,
                       sum(total_amount) as billed, sum(paid_amount) as paid, sum(balance) as balance
                from reporting.v_invoice_balances
                where school_id = ? and academic_year_id = ? and (term_id = ? or term_id is null)
                group by grade_name, grade_sequence order by grade_sequence nulls last
                """, (rs, n) -> {
            BigDecimal billed = money(rs, "billed");
            BigDecimal paid = money(rs, "paid");
            return new DashboardResponses.GradeCollection(rs.getString("grade_name"), rs.getLong("students"), billed, paid,
                    money(rs, "balance"), billed.signum() == 0 ? HUNDRED.setScale(2) : percent(paid, billed));
        }, schoolId, academicYearId, termId);
    }

    @Override
    public List<DashboardResponses.AgeingBucket> ageing(UUID schoolId, LocalDate today) {
        List<DashboardResponses.AgeingBucket> found = jdbc.query("""
                select case
                         when due_date is null or due_date >= ? then 'NOT_DUE'
                         when ? - due_date <= 30 then '1_30'
                         when ? - due_date <= 60 then '31_60'
                         when ? - due_date <= 90 then '61_90'
                         else 'OVER_90' end as bucket,
                       sum(balance) as amount, count(*) as invoices
                from reporting.v_invoice_balances
                where school_id = ? and balance > 0
                group by 1
                """, (rs, n) -> new DashboardResponses.AgeingBucket(rs.getString("bucket"), money(rs, "amount"),
                rs.getLong("invoices")), Date.valueOf(today), Date.valueOf(today), Date.valueOf(today), Date.valueOf(today), schoolId);
        // always the five buckets, in order, so charts keep their shape
        List<DashboardResponses.AgeingBucket> ordered = new ArrayList<>();
        for (String bucket : List.of("NOT_DUE", "1_30", "31_60", "61_90", "OVER_90")) {
            ordered.add(found.stream().filter(b -> b.bucket().equals(bucket)).findFirst()
                    .orElse(new DashboardResponses.AgeingBucket(bucket, BigDecimal.ZERO.setScale(2), 0)));
        }
        return ordered;
    }

    @Override
    public long debtors(UUID schoolId) {
        Long count = jdbc.queryForObject("""
                select count(*) from (
                    select student_id from reporting.v_invoice_balances where school_id = ?
                    group by student_id having sum(balance) > 0) d
                """, Long.class, schoolId);
        return count == null ? 0 : count;
    }

    @Override
    public BigDecimal expensesPaid(UUID schoolId, LocalDate from, LocalDate to) {
        BigDecimal total = jdbc.queryForObject("""
                select coalesce(sum(amount), 0) from reporting.v_expense_payments
                where school_id = ? and payment_date between ? and ?
                """, BigDecimal.class, schoolId, Date.valueOf(from), Date.valueOf(to));
        return total == null ? BigDecimal.ZERO.setScale(2) : total.setScale(2, RoundingMode.HALF_UP);
    }

    // ------------------------------------------------------------------ results

    @Override
    public DashboardResponses.ResultsSummary latestPublishedResults(UUID schoolId) {
        List<UUID> latest = jdbc.query("""
                select examination_id from reporting.v_report_cards
                where school_id = ? and status = 'PUBLISHED'
                group by examination_id order by max(published_at) desc limit 1
                """, (rs, n) -> rs.getObject("examination_id", UUID.class), schoolId);
        if (latest.isEmpty()) {
            return null;
        }
        UUID examinationId = latest.getFirst();
        List<DashboardResponses.ClassAverage> classes = jdbc.query("""
                select class_name, avg(overall_average) as average, count(*) as students from reporting.v_report_cards
                where school_id = ? and examination_id = ? and status = 'PUBLISHED' and overall_average is not null
                group by class_name, grade_sequence order by grade_sequence, class_name
                """, (rs, n) -> new DashboardResponses.ClassAverage(rs.getString("class_name"),
                scale(rs.getBigDecimal("average")), rs.getLong("students")), schoolId, examinationId);
        return jdbc.queryForObject("""
                select max(examination_name) as name, avg(overall_average) as average from reporting.v_report_cards
                where school_id = ? and examination_id = ? and status = 'PUBLISHED'
                """, (rs, n) -> new DashboardResponses.ResultsSummary(rs.getString("name"), scale(rs.getBigDecimal("average")),
                classes), schoolId, examinationId);
    }

    // ------------------------------------------------------------------ staff

    @Override
    public List<StaffRow> staff(UUID schoolId) {
        return jdbc.query("""
                select employee_id, department_name, employment_status, gender, is_teacher from reporting.v_staff
                where school_id = ? and employment_status in ('ACTIVE', 'ON_LEAVE')
                """, (rs, n) -> new StaffRow(rs.getObject("employee_id", UUID.class), rs.getString("department_name"),
                rs.getString("employment_status"), rs.getString("gender"), rs.getBoolean("is_teacher")), schoolId);
    }

    @Override
    public DashboardResponses.StaffAttendanceToday staffAttendance(UUID schoolId, LocalDate day) {
        return jdbc.queryForObject("""
                select count(*) as marked,
                       count(*) filter (where status = 'PRESENT') as present,
                       count(*) filter (where status = 'LATE') as late,
                       count(*) filter (where status = 'ABSENT') as absent,
                       count(*) filter (where status = 'ON_LEAVE') as on_leave
                from reporting.v_staff_attendance where school_id = ? and attendance_date = ?
                """, (rs, n) -> new DashboardResponses.StaffAttendanceToday(rs.getLong("marked"), rs.getLong("present"),
                rs.getLong("late"), rs.getLong("absent"), rs.getLong("on_leave")), schoolId, Date.valueOf(day));
    }

    @Override
    public long onLeave(UUID schoolId, LocalDate day) {
        Long count = jdbc.queryForObject("""
                select count(distinct employee_id) from reporting.v_leave_requests
                where school_id = ? and approval_status = 'APPROVED' and ? between start_date and end_date
                """, Long.class, schoolId, Date.valueOf(day));
        return count == null ? 0 : count;
    }

    @Override
    public long pendingLeaveRequests(UUID schoolId) {
        Long count = jdbc.queryForObject(
                "select count(*) from reporting.v_leave_requests where school_id = ? and approval_status = 'PENDING'",
                Long.class, schoolId);
        return count == null ? 0 : count;
    }

    @Override
    public List<DashboardResponses.ContractEnding> contractsEnding(UUID schoolId, LocalDate from, LocalDate to) {
        return jdbc.query("""
                select employee_id, full_name, contract_type, end_date from reporting.v_contracts
                where school_id = ? and status = 'ACTIVE' and end_date between ? and ?
                order by end_date, full_name
                """, (rs, n) -> new DashboardResponses.ContractEnding(rs.getObject("employee_id", UUID.class),
                rs.getString("full_name"), rs.getString("contract_type"), rs.getDate("end_date").toLocalDate()),
                schoolId, Date.valueOf(from), Date.valueOf(to));
    }

    @Override
    public List<DashboardResponses.PayrollMonth> payrollRuns(UUID schoolId, int limit) {
        return jdbc.query("""
                select period_name, start_date, status, employees, gross, deductions, net, employer_contributions
                from reporting.v_payroll_runs
                where school_id = ? and status <> 'CANCELLED'
                order by start_date desc limit ?
                """, (rs, n) -> new DashboardResponses.PayrollMonth(rs.getString("period_name"),
                rs.getDate("start_date").toLocalDate(), rs.getString("status"), rs.getLong("employees"), money(rs, "gross"),
                money(rs, "deductions"), money(rs, "net"), money(rs, "employer_contributions")), schoolId, limit);
    }

    // ------------------------------------------------------------------ helpers

    private static BigDecimal money(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return value == null ? BigDecimal.ZERO.setScale(2) : value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    /** part / whole × 100 with two decimals; null when the whole is zero. */
    static BigDecimal percent(long part, long whole) {
        return whole == 0 ? null : percent(BigDecimal.valueOf(part), BigDecimal.valueOf(whole));
    }

    static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        return whole.signum() == 0 ? null : part.multiply(HUNDRED).divide(whole, 2, RoundingMode.HALF_UP);
    }
}
