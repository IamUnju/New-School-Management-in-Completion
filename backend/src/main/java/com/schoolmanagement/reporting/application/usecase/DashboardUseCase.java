package com.schoolmanagement.reporting.application.usecase;

import com.schoolmanagement.accounting.AccountingApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.events.EventsApi;
import com.schoolmanagement.reporting.application.dto.response.DashboardResponses;
import com.schoolmanagement.reporting.application.port.DashboardReader;
import com.schoolmanagement.shared.config.RedisConfig;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Dashboards for the administrator / head teacher, the accountant and HR. Read-only: figures come from the reporting
 * views (balances always derived from invoices and payments, never stored) and the public APIs of other modules.
 * Each dashboard is cached in Redis for two minutes per school ({@link RedisConfig#CACHE_DASHBOARDS}); the key always
 * holds the school id so one school never sees another's figures.
 */
@Service
public class DashboardUseCase {

    static final String KEY_SCHOOL = "'school:' + T(com.schoolmanagement.shared.security.tenant.TenantContext).requireSchoolId()";
    static final String KEY_FINANCE = "'finance:' + T(com.schoolmanagement.shared.security.tenant.TenantContext).requireSchoolId()";
    static final String KEY_HR = "'hr:' + T(com.schoolmanagement.shared.security.tenant.TenantContext).requireSchoolId()";

    private static final ZoneId ZONE = ZoneId.of("Africa/Dar_es_Salaam");
    private static final int ATTENDANCE_TREND_DAYS = 14;
    private static final int COLLECTION_TREND_DAYS = 30;
    private static final int UPCOMING_DAYS = 14;
    private static final int CONTRACT_WARNING_DAYS = 60;
    private static final int PAYROLL_MONTHS = 6;

    private final DashboardReader reader;
    private final CoreApi core;
    private final AccountingApi accounting;
    private final EventsApi events;
    private final Clock clock;

    public DashboardUseCase(DashboardReader reader, CoreApi core, AccountingApi accounting, EventsApi events, Clock clock) {
        this.reader = reader;
        this.core = core;
        this.accounting = accounting;
        this.events = events;
        this.clock = clock;
    }

    /** Where we are in the school calendar: the current year and its active term (either may be missing). */
    private record Calendar(Optional<CoreApi.AcademicYearSummary> year, Optional<CoreApi.TermSummary> term) {
    }

    private Calendar calendar() {
        Optional<CoreApi.AcademicYearSummary> year = core.currentAcademicYear();
        Optional<CoreApi.TermSummary> term = core.activeTerm()
                .filter(t -> year.map(y -> y.id().equals(t.academicYearId())).orElse(true));
        return new Calendar(year, term);
    }

    private String currency(UUID schoolId) {
        return core.findSchool(schoolId).map(CoreApi.SchoolSummary::currencyCode).orElse("TZS");
    }

    // ------------------------------------------------------------------ school

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = RedisConfig.CACHE_DASHBOARDS, key = KEY_SCHOOL)
    public DashboardResponses.SchoolDashboard school() {
        UUID schoolId = TenantContext.requireSchoolId();
        LocalDate today = LocalDate.now(clock);
        Calendar cal = calendar();

        DashboardResponses.StudentStats students = cal.year()
                .map(y -> reader.studentCounts(schoolId, y.id()))
                .map(c -> new DashboardResponses.StudentStats(c.active(), c.female(), c.male(), c.boarders(), c.byLevel(), c.byGrade()))
                .orElse(new DashboardResponses.StudentStats(0, 0, 0, 0, List.of(), List.of()));

        List<DashboardResponses.DayAttendance> trend = reader.attendanceByDay(schoolId, today.minusDays(ATTENDANCE_TREND_DAYS * 2L), today);
        // copies, not views: cached values are rebuilt from JSON, and list views (subList, reversed) cannot be
        trend = new ArrayList<>(trend.subList(Math.max(0, trend.size() - ATTENDANCE_TREND_DAYS), trend.size()));
        DashboardResponses.DayAttendance attendanceToday = trend.stream().filter(d -> d.date().equals(today)).findFirst()
                .orElse(new DashboardResponses.DayAttendance(today, 0, 0, 0, 0, null));

        List<DashboardResponses.GradeCollection> byGrade = feesByGrade(schoolId, cal);
        BigDecimal collectedToday = total(reader.collectionsByDay(schoolId, today, today));
        BigDecimal collectedThisMonth = total(reader.collectionsByDay(schoolId, today.withDayOfMonth(1), today));

        List<DashboardReader.StaffRow> staff = reader.staff(schoolId);
        DashboardResponses.StaffStats staffStats = new DashboardResponses.StaffStats(staff.size(),
                staff.stream().filter(DashboardReader.StaffRow::teacher).count(), reader.onLeave(schoolId, today));

        return new DashboardResponses.SchoolDashboard(OffsetDateTime.now(clock), currency(schoolId),
                cal.year().map(CoreApi.AcademicYearSummary::name).orElse(null),
                cal.term().map(CoreApi.TermSummary::name).orElse(null), students, attendanceToday, trend,
                summarise(byGrade), collectedToday, collectedThisMonth, byGrade, staffStats,
                reader.latestPublishedResults(schoolId), upcoming(today));
    }

    private List<DashboardResponses.Upcoming> upcoming(LocalDate today) {
        OffsetDateTime from = today.atStartOfDay(ZONE).toOffsetDateTime();
        OffsetDateTime to = today.plusDays(UPCOMING_DAYS + 1L).atStartOfDay(ZONE).toOffsetDateTime();
        return events.eventsStartingBetween(from, to).stream()
                .sorted(Comparator.comparing(EventsApi.EventInfo::start))
                .limit(8)
                .map(e -> new DashboardResponses.Upcoming(e.id(), e.title(), e.type(), e.start(), e.location()))
                .toList();
    }

    // ------------------------------------------------------------------ accountant

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = RedisConfig.CACHE_DASHBOARDS, key = KEY_FINANCE)
    public DashboardResponses.FinanceDashboard finance() {
        UUID schoolId = TenantContext.requireSchoolId();
        LocalDate today = LocalDate.now(clock);
        Calendar cal = calendar();

        List<DashboardResponses.DayAmount> daily = fillDays(reader.collectionsByDay(schoolId,
                today.minusDays(COLLECTION_TREND_DAYS - 1L), today), today.minusDays(COLLECTION_TREND_DAYS - 1L), today);
        LocalDate monthStart = today.withDayOfMonth(1);
        BigDecimal collectedToday = daily.getLast().amount();
        BigDecimal collectedThisMonth = total(reader.collectionsByDay(schoolId, monthStart, today));
        BigDecimal collectedThisTerm = cal.term()
                .map(t -> total(reader.collectionsByDay(schoolId, t.startDate(), today.isBefore(t.endDate()) ? today : t.endDate())))
                .orElse(Money.ZERO);

        List<DashboardResponses.GradeCollection> byGrade = feesByGrade(schoolId, cal);
        List<DashboardResponses.AgeingBucket> ageing = reader.ageing(schoolId, today);
        BigDecimal outstanding = ageing.stream().map(DashboardResponses.AgeingBucket::amount).reduce(Money.ZERO, BigDecimal::add);
        AccountingApi.CashPosition cash = accounting.cashPosition();

        return new DashboardResponses.FinanceDashboard(OffsetDateTime.now(clock), currency(schoolId),
                cal.term().map(CoreApi.TermSummary::name).orElse(null), collectedToday, collectedThisMonth, collectedThisTerm,
                summarise(byGrade), outstanding, reader.debtors(schoolId), daily,
                reader.collectionsByMethod(schoolId, monthStart, today), byGrade, ageing,
                new DashboardResponses.CashPosition(cash.cash(), cash.bank(), cash.mobile(), cash.total()),
                reader.expensesPaid(schoolId, monthStart, today));
    }

    // ------------------------------------------------------------------ HR

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = RedisConfig.CACHE_DASHBOARDS, key = KEY_HR)
    public DashboardResponses.HrDashboard hr() {
        UUID schoolId = TenantContext.requireSchoolId();
        LocalDate today = LocalDate.now(clock);
        List<DashboardReader.StaffRow> staff = reader.staff(schoolId);
        long teachers = staff.stream().filter(DashboardReader.StaffRow::teacher).count();
        return new DashboardResponses.HrDashboard(OffsetDateTime.now(clock), currency(schoolId), staff.size(), teachers,
                staff.size() - teachers,
                countBy(staff, s -> s.departmentName() == null ? "—" : s.departmentName()),
                countBy(staff, DashboardReader.StaffRow::status),
                countBy(staff, s -> s.gender() == null ? "—" : s.gender()),
                reader.staffAttendance(schoolId, today), reader.onLeave(schoolId, today), reader.pendingLeaveRequests(schoolId),
                reader.contractsEnding(schoolId, today, today.plusDays(CONTRACT_WARNING_DAYS)),
                new ArrayList<>(reader.payrollRuns(schoolId, PAYROLL_MONTHS).reversed()));
    }

    // ------------------------------------------------------------------ helpers

    private List<DashboardResponses.GradeCollection> feesByGrade(UUID schoolId, Calendar cal) {
        if (cal.year().isEmpty() || cal.term().isEmpty()) {
            return List.of();
        }
        return reader.feesByGrade(schoolId, cal.year().get().id(), cal.term().get().id());
    }

    /** Totals of a term over every grade level; 100 % paid when nothing is billed. */
    static DashboardResponses.FeeSummary summarise(List<DashboardResponses.GradeCollection> grades) {
        BigDecimal billed = grades.stream().map(DashboardResponses.GradeCollection::billed).reduce(Money.ZERO, BigDecimal::add);
        BigDecimal paid = grades.stream().map(DashboardResponses.GradeCollection::paid).reduce(Money.ZERO, BigDecimal::add);
        BigDecimal balance = grades.stream().map(DashboardResponses.GradeCollection::balance).reduce(Money.ZERO, BigDecimal::add);
        BigDecimal percent = billed.signum() == 0 ? BigDecimal.valueOf(100).setScale(2)
                : paid.multiply(BigDecimal.valueOf(100)).divide(billed, 2, RoundingMode.HALF_UP);
        return new DashboardResponses.FeeSummary(billed, paid, balance, percent);
    }

    static BigDecimal total(List<DashboardResponses.DayAmount> days) {
        return days.stream().map(DashboardResponses.DayAmount::amount).filter(Objects::nonNull).reduce(Money.ZERO, BigDecimal::add);
    }

    /** One entry per calendar day between the dates, zero where nothing was collected (charts need a continuous axis). */
    static List<DashboardResponses.DayAmount> fillDays(List<DashboardResponses.DayAmount> found, LocalDate from, LocalDate to) {
        Map<LocalDate, BigDecimal> byDay = found.stream()
                .collect(Collectors.toMap(DashboardResponses.DayAmount::date, DashboardResponses.DayAmount::amount, BigDecimal::add));
        return from.datesUntil(to.plusDays(1))
                .map(d -> new DashboardResponses.DayAmount(d, byDay.getOrDefault(d, Money.ZERO)))
                .toList();
    }

    private static <T> List<DashboardResponses.CountRow> countBy(List<T> rows, Function<T, String> label) {
        Map<String, Long> counts = rows.stream().collect(Collectors.groupingBy(label, TreeMap::new, Collectors.counting()));
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> new DashboardResponses.CountRow(e.getKey(), e.getValue()))
                .toList();
    }
}
