package com.schoolmanagement.reporting.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.events.EventsApi;
import com.schoolmanagement.examinations.ExaminationsApi;
import com.schoolmanagement.finance.FinanceApi;
import com.schoolmanagement.reporting.application.dto.response.PortalResponses;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.AuthenticatedUser;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.authorization.PortalAccess;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The parent and student portals' home: which children the signed-in user follows, and for each child the class,
 * attendance this term, fee balance, examination numbers, published results (trend) and what is coming up. Composed
 * only from the public APIs of the owning modules; ownership of the student is checked at the endpoint.
 */
@Service
public class PortalOverviewUseCase {

    private static final ZoneId ZONE = ZoneId.of("Africa/Dar_es_Salaam");
    static final int MAX_CALENDAR_DAYS = 120;
    private static final int UPCOMING_DAYS = 30;

    private final StudentsApi students;
    private final CoreApi core;
    private final FinanceApi finance;
    private final ExaminationsApi examinations;
    private final EventsApi events;
    private final AcademicsApi academics;
    private final Clock clock;

    public PortalOverviewUseCase(StudentsApi students, CoreApi core, FinanceApi finance, ExaminationsApi examinations,
                                 EventsApi events, AcademicsApi academics, Clock clock) {
        this.students = students;
        this.core = core;
        this.finance = finance;
        this.examinations = examinations;
        this.events = events;
        this.academics = academics;
        this.clock = clock;
    }

    /** The children of a parent account, and/or the student behind a student account. */
    @Transactional(readOnly = true)
    public List<PortalResponses.Child> children() {
        AuthenticatedUser user = CurrentUser.require();
        Set<UUID> ids = new LinkedHashSet<>();
        UUID self = null;
        if (user.hasPermission(PortalAccess.STUDENT_PERMISSION)) {
            self = students.findStudentByUserId(user.userId()).map(StudentsApi.StudentSummary::id).orElse(null);
            if (self != null) {
                ids.add(self);
            }
        }
        if (user.hasPermission(PortalAccess.PARENT_PERMISSION)) {
            ids.addAll(students.studentIdsOfGuardianUser(user.userId()));
        }
        Optional<CoreApi.AcademicYearSummary> year = core.currentAcademicYear();
        UUID selfId = self;
        return students.findStudents(ids).stream()
                .sorted(Comparator.comparing(StudentsApi.StudentSummary::fullName))
                .map(s -> toChild(s, year, s.id().equals(selfId)))
                .toList();
    }

    @Transactional(readOnly = true)
    public PortalResponses.ChildOverview overview(UUID studentId) {
        StudentsApi.StudentSummary student = require(studentId);
        Optional<CoreApi.AcademicYearSummary> year = core.currentAcademicYear();
        Optional<CoreApi.TermSummary> term = core.activeTerm()
                .filter(t -> year.map(y -> y.id().equals(t.academicYearId())).orElse(false));
        PortalResponses.Child child = toChild(student, year, CurrentUser.require().userId().equals(student.userId()));
        LocalDate today = LocalDate.now(clock);

        PortalResponses.Attendance attendance = term.map(t -> attendance(studentId, t, today)).orElse(null);
        PortalResponses.Fees fees = fees(studentId, year, term);

        Map<UUID, CoreApi.TermSummary> terms = termsById();
        List<PortalResponses.ExamNumber> numbers = examinations.examinationNumbersOf(studentId).stream()
                .filter(n -> year.map(y -> y.id().equals(n.academicYearId())).orElse(true))
                .map(n -> new PortalResponses.ExamNumber(n.examinationId(), n.examinationName(), n.examinationStatus(),
                        n.number(), n.numberStatus(), n.issuedAt()))
                .toList();

        List<PortalResponses.CalendarItem> upcoming = calendarItems(child, today, today.plusDays(UPCOMING_DAYS)).stream()
                .limit(5).toList();
        int announcements = events.activeAnnouncementsFor(viewer(child)).size();
        return new PortalResponses.ChildOverview(child, year.map(CoreApi.AcademicYearSummary::name).orElse(null),
                term.map(CoreApi.TermSummary::name).orElse(null), attendance, fees, numbers, results(studentId, terms),
                upcoming, announcements);
    }

    /** Events for the child's audience, holidays, and the examination papers of the child's class, in date order. */
    @Transactional(readOnly = true)
    public List<PortalResponses.CalendarItem> calendar(UUID studentId, LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new BusinessRuleViolationException("CALENDAR_DATES", "Give a start date and an end date after it.");
        }
        if (from.plusDays(MAX_CALENDAR_DAYS).isBefore(to)) {
            throw new BusinessRuleViolationException("CALENDAR_RANGE", "Ask for at most " + MAX_CALENDAR_DAYS + " days at a time.");
        }
        PortalResponses.Child child = toChild(require(studentId), core.currentAcademicYear(), false);
        return calendarItems(child, from, to);
    }

    @Transactional(readOnly = true)
    public List<PortalResponses.Announcement> announcements(UUID studentId) {
        PortalResponses.Child child = toChild(require(studentId), core.currentAcademicYear(), false);
        return events.activeAnnouncementsFor(viewer(child)).stream()
                .sorted(Comparator.comparing(EventsApi.AnnouncementInfo::publishedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(a -> new PortalResponses.Announcement(a.id(), a.title(), a.content(), a.publishedAt(), a.expiresAt()))
                .toList();
    }

    // ------------------------------------------------------------------ parts

    private StudentsApi.StudentSummary require(UUID studentId) {
        return students.findStudent(studentId).orElseThrow(() -> new ResourceNotFoundException("Student", studentId));
    }

    private PortalResponses.Child toChild(StudentsApi.StudentSummary s, Optional<CoreApi.AcademicYearSummary> year, boolean self) {
        Optional<CoreApi.ClassSummary> schoolClass = year.flatMap(y -> students.findEnrollment(s.id(), y.id()))
                .flatMap(e -> core.findClass(e.classId()));
        String gradeName = schoolClass.flatMap(c -> core.findGradeLevel(c.gradeLevelId()))
                .map(CoreApi.GradeLevelSummary::name).orElse(null);
        return new PortalResponses.Child(s.id(), s.admissionNumber(), s.fullName(), s.gender(), s.status(),
                schoolClass.map(CoreApi.ClassSummary::id).orElse(null), schoolClass.map(CoreApi.ClassSummary::name).orElse(null),
                gradeName, self);
    }

    private PortalResponses.Attendance attendance(UUID studentId, CoreApi.TermSummary term, LocalDate today) {
        LocalDate to = today.isBefore(term.endDate()) ? today : term.endDate();
        if (to.isBefore(term.startDate())) {
            return new PortalResponses.Attendance(term.startDate(), term.startDate(), 0, 0, null); // term not started yet
        }
        StudentsApi.AttendanceCount count = students.attendanceCounts(List.of(studentId), term.startDate(), to)
                .getOrDefault(studentId, new StudentsApi.AttendanceCount(0, 0));
        int days = count.present() + count.absent();
        BigDecimal percent = days == 0 ? null
                : BigDecimal.valueOf(count.present() * 100L).divide(BigDecimal.valueOf(days), 1, RoundingMode.HALF_UP);
        return new PortalResponses.Attendance(term.startDate(), to, count.present(), count.absent(), percent);
    }

    private PortalResponses.Fees fees(UUID studentId, Optional<CoreApi.AcademicYearSummary> year,
                                      Optional<CoreApi.TermSummary> term) {
        Optional<FinanceApi.AccountSummary> account = finance.findAccount(studentId);
        String currency = account.map(FinanceApi.AccountSummary::currencyCode).orElse("TZS");
        BigDecimal balance = account.map(FinanceApi.AccountSummary::totalBalance).orElse(BigDecimal.ZERO.setScale(2));
        if (year.isEmpty() || term.isEmpty()) {
            return new PortalResponses.Fees(account.map(FinanceApi.AccountSummary::controlNumber).orElse(null), currency,
                    balance, null, null, null, null);
        }
        FinanceApi.FeeStatus status = finance.getFeeStatus(studentId, year.get().id(), term.get().id());
        return new PortalResponses.Fees(account.map(FinanceApi.AccountSummary::controlNumber).orElse(null), currency, balance,
                status.billed(), status.paid(), status.arrears(), status.percentPaid());
    }

    private Map<UUID, CoreApi.TermSummary> termsById() {
        // results span years: collect the terms of every year the school has
        return core.academicYears().stream().flatMap(y -> core.termsOfYear(y.id()).stream())
                .collect(Collectors.toMap(CoreApi.TermSummary::id, Function.identity(), (a, b) -> a));
    }

    private List<PortalResponses.ResultPoint> results(UUID studentId, Map<UUID, CoreApi.TermSummary> terms) {
        return examinations.publishedHistory(studentId).stream()
                .map(r -> {
                    CoreApi.TermSummary t = terms.get(r.termId());
                    return new PortalResponses.ResultPoint(r.reportCardId(), r.examinationName(), t == null ? null : t.name(),
                            t == null ? null : t.academicYearName(), r.average(), r.grade(), r.division(), r.totalPoints(),
                            r.classPosition(), r.classSize(), r.publishedAt());
                })
                .toList();
    }

    /** A parent or student sees what is addressed to everyone, to parents/students, and to the child's class or grade. */
    private EventsApi.Viewer viewer(PortalResponses.Child child) {
        if (child.classId() == null) {
            return new EventsApi.Viewer(false, true, Set.of(), Set.of());
        }
        Set<UUID> grades = core.findClass(child.classId()).map(c -> Set.of(c.gradeLevelId())).orElse(Set.of());
        return new EventsApi.Viewer(false, true, Set.of(child.classId()), grades);
    }

    private List<PortalResponses.CalendarItem> calendarItems(PortalResponses.Child child, LocalDate from, LocalDate to) {
        List<PortalResponses.CalendarItem> items = new ArrayList<>();
        for (EventsApi.EventInfo e : events.eventsFor(viewer(child), from, to)) {
            items.add(new PortalResponses.CalendarItem("EVENT", e.id(), e.title(), e.type(),
                    e.start().atZoneSameInstant(ZONE).toLocalDate(),
                    e.end() == null ? null : e.end().atZoneSameInstant(ZONE).toLocalDate(), e.start(), e.end(), e.allDay(),
                    e.location()));
        }
        for (EventsApi.HolidayInfo h : events.holidays(from, to)) {
            items.add(new PortalResponses.CalendarItem("HOLIDAY", h.id(), h.name(), "HOLIDAY", h.startDate(), h.endDate(),
                    null, null, true, null));
        }
        if (child.classId() != null) {
            Map<UUID, String> subjectNames = new java.util.HashMap<>();
            for (ExaminationsApi.ScheduledPaper p : examinations.schedulesBetween(from, to)) {
                if (!child.classId().equals(p.classId())) {
                    continue;
                }
                String subject = subjectNames.computeIfAbsent(p.subjectId(),
                        id -> academics.findSubject(id).map(AcademicsApi.SubjectSummary::name).orElse(""));
                items.add(new PortalResponses.CalendarItem("EXAM", p.scheduleId(), p.examinationName() + " — " + subject, "EXAM",
                        p.date(), p.date(), p.date().atTime(p.startTime()).atZone(ZONE).toOffsetDateTime(),
                        p.date().atTime(p.endTime()).atZone(ZONE).toOffsetDateTime(), false, null));
            }
        }
        items.sort(Comparator.comparing(PortalResponses.CalendarItem::startDate)
                .thenComparing(i -> i.start() == null ? i.startDate().atStartOfDay(ZONE).toOffsetDateTime() : i.start()));
        return items;
    }
}
