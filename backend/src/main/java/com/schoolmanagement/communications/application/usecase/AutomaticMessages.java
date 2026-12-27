package com.schoolmanagement.communications.application.usecase;

import com.schoolmanagement.academics.AcademicsApi;
import com.schoolmanagement.communications.CommunicationsApi;
import com.schoolmanagement.core.CoreApi;
import com.schoolmanagement.events.EventsApi;
import com.schoolmanagement.examinations.ExaminationsApi;
import com.schoolmanagement.finance.FinanceApi;
import com.schoolmanagement.hr.HrApi;
import com.schoolmanagement.students.StudentsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Automatic messages that are not a direct reaction to one event: fee reminders (7 days and 1 day before the due date,
 * then weekly while overdue), event reminders the day before, and examination-schedule reminders to the subject teacher
 * the day before each paper; plus the event-driven absence, event and announcement messages. Every message has a
 * deterministic source id, so running a job twice never sends twice.
 */
@Service
public class AutomaticMessages {

    static final ZoneId ZONE = ZoneId.of("Africa/Dar_es_Salaam");
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final CommunicationsApi communications;
    private final FinanceApi finance;
    private final StudentsApi students;
    private final CoreApi core;
    private final EventsApi events;
    private final ExaminationsApi examinations;
    private final AcademicsApi academics;
    private final HrApi hr;
    private final AudienceRecipients audiences;

    public AutomaticMessages(CommunicationsApi communications, FinanceApi finance, StudentsApi students, CoreApi core,
                             EventsApi events, ExaminationsApi examinations, AcademicsApi academics, HrApi hr,
                             AudienceRecipients audiences) {
        this.communications = communications;
        this.finance = finance;
        this.students = students;
        this.core = core;
        this.events = events;
        this.examinations = examinations;
        this.academics = academics;
        this.hr = hr;
        this.audiences = audiences;
    }

    /** Which reminder (if any) an invoice due on {@code dueDate} gets on {@code today}: D7, D1, or O{days overdue}. */
    public static Optional<String> feeReminderKind(LocalDate dueDate, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, dueDate);
        if (days == 7) {
            return Optional.of("D7");
        }
        if (days == 1) {
            return Optional.of("D1");
        }
        if (days < 0 && (-days) % 7 == 0) {
            return Optional.of("O" + (-days));
        }
        return Optional.empty();
    }

    /** @return number of reminders queued */
    @Transactional
    public int feeReminders(LocalDate today) {
        int queued = 0;
        Map<String, String> school = school();
        for (FinanceApi.DueInvoice invoice : finance.invoicesWithBalanceDueBetween(today.minusYears(1), today.plusDays(7))) {
            Optional<String> kind = feeReminderKind(invoice.dueDate(), today);
            if (kind.isEmpty()) {
                continue;
            }
            boolean overdue = kind.get().startsWith("O");
            Map<String, String> values = new HashMap<>(school);
            students.findStudent(invoice.studentId()).ifPresent(s -> values.put("student_name", s.fullName()));
            values.put("balance", money(invoice.balance()));
            values.put("invoice_number", invoice.invoiceNumber());
            values.put("due_date", DATE.format(invoice.dueDate()));
            values.put("days_overdue", overdue ? kind.get().substring(1) : "0");
            values.put("control_number", finance.findAccount(invoice.studentId()).map(FinanceApi.AccountSummary::controlNumber).orElse(""));
            if (toGuardian(overdue ? "FEE_OVERDUE" : "FEE_REMINDER", sourceId(invoice.invoiceId(), kind.get()), invoice.studentId(), values)) {
                queued++;
            }
        }
        return queued;
    }

    /** Reminders for events tomorrow that notify parents. */
    @Transactional
    public int eventReminders(LocalDate today) {
        int queued = 0;
        LocalDate tomorrow = today.plusDays(1);
        for (EventsApi.EventInfo e : events.eventsStartingBetween(tomorrow.atStartOfDay(ZONE).toOffsetDateTime(),
                tomorrow.plusDays(1).atStartOfDay(ZONE).toOffsetDateTime())) {
            if (!e.notifyParents()) {
                continue;
            }
            Map<String, String> values = eventValues(e);
            if (communications.queue(new CommunicationsApi.Message("EVENT_REMINDER", sourceId(e.id(), "reminder"), "SMS", values,
                    audiences.resolve(specs(e.audiences()))))) {
                queued++;
            }
        }
        return queued;
    }

    /** Tells each subject teacher about tomorrow's papers of their classes. */
    @Transactional
    public int examScheduleReminders(LocalDate today) {
        LocalDate tomorrow = today.plusDays(1);
        List<ExaminationsApi.ScheduledPaper> papers = examinations.schedulesBetween(tomorrow, tomorrow);
        if (papers.isEmpty()) {
            return 0;
        }
        int queued = 0;
        Map<String, String> school = school();
        Map<String, Map<UUID, UUID>> teachersByTerm = new HashMap<>();
        Map<UUID, List<AcademicsApi.ClassSubjectSummary>> subjectsByYear = new HashMap<>();
        for (ExaminationsApi.ScheduledPaper p : papers) {
            List<AcademicsApi.ClassSubjectSummary> classSubjects = subjectsByYear.computeIfAbsent(p.academicYearId(),
                    academics::classSubjectsOfYear);
            Optional<AcademicsApi.ClassSubjectSummary> cs = classSubjects.stream()
                    .filter(c -> c.classId().equals(p.classId()) && c.subjectId().equals(p.subjectId())).findFirst();
            if (cs.isEmpty()) {
                continue;
            }
            UUID teacherId = teachersByTerm.computeIfAbsent(p.academicYearId() + "|" + p.termId(),
                    k -> academics.teachersOfClassSubjects(p.academicYearId(), p.termId())).get(cs.get().id());
            Optional<HrApi.EmployeeSummary> teacher = teacherId == null ? Optional.empty() : hr.findEmployee(teacherId);
            if (teacher.isEmpty() || teacher.get().phone() == null) {
                continue;
            }
            Map<String, String> values = new HashMap<>(school);
            values.put("date", DATE.format(p.date()));
            values.put("subject_name", cs.get().subjectName());
            values.put("examination_name", p.examinationName());
            values.put("class_name", core.findClass(p.classId()).map(CoreApi.ClassSummary::name).orElse(""));
            values.put("start_time", TIME.format(p.startTime()));
            if (communications.queue(new CommunicationsApi.Message("EXAM_SCHEDULE", sourceId(p.scheduleId(), teacherId.toString()), "SMS",
                    values, List.of(new CommunicationsApi.Recipient(teacher.get().userId(), teacher.get().phone(), teacher.get().fullName()))))) {
                queued++;
            }
        }
        return queued;
    }

    @Transactional
    public boolean studentAbsent(UUID studentId, LocalDate date) {
        Map<String, String> values = new HashMap<>(school());
        students.findStudent(studentId).ifPresent(s -> values.put("student_name", s.fullName()));
        values.put("date", DATE.format(date));
        return toGuardian("STUDENT_ABSENT", sourceId(studentId, date.toString()), studentId, values);
    }

    @Transactional
    public boolean eventAnnounced(UUID eventId) {
        return events.findEvent(eventId).filter(e -> e.notifyParents() && "SCHEDULED".equals(e.status()))
                .map(e -> communications.queue(new CommunicationsApi.Message("EVENT_ANNOUNCED", e.id(), "SMS", eventValues(e),
                        audiences.resolve(specs(e.audiences()))))).orElse(false);
    }

    @Transactional
    public boolean announcementPublished(UUID announcementId) {
        return events.findAnnouncement(announcementId).filter(EventsApi.AnnouncementInfo::sendSms).map(a -> {
            Map<String, String> values = new HashMap<>(school());
            values.put("title", a.title());
            values.put("content", a.content());
            return communications.queue(new CommunicationsApi.Message("ANNOUNCEMENT", a.id(), "SMS", values,
                    audiences.resolve(specs(a.audiences()))));
        }).orElse(false);
    }

    private Map<String, String> eventValues(EventsApi.EventInfo e) {
        Map<String, String> values = new HashMap<>(school());
        values.put("title", e.title());
        values.put("date", DATE.format(e.start().atZoneSameInstant(ZONE)) + (e.allDay() ? "" : " " + TIME.format(e.start().atZoneSameInstant(ZONE))));
        values.put("location_text", e.location() == null ? "" : ", " + e.location());
        values.put("description", e.description() == null ? "" : e.description());
        return values;
    }

    private boolean toGuardian(String type, UUID sourceId, UUID studentId, Map<String, String> values) {
        List<CommunicationsApi.Recipient> recipients = students.primaryContact(studentId)
                .map(c -> List.of(new CommunicationsApi.Recipient(c.userId(), c.phone(), c.fullName()))).orElse(List.of());
        return communications.queue(new CommunicationsApi.Message(type, sourceId, "SMS", values, recipients));
    }

    static List<AudienceRecipients.Spec> specs(List<EventsApi.AudienceInfo> list) {
        return list.stream().map(a -> new AudienceRecipients.Spec(a.type(), a.classId(), a.gradeLevelId())).toList();
    }

    private Map<String, String> school() {
        Map<String, String> values = new HashMap<>();
        core.findSchool(com.schoolmanagement.shared.security.tenant.TenantContext.requireSchoolId()).ifPresent(s -> {
            values.put("school_name", s.name());
            values.put("currency", s.currencyCode());
        });
        return values;
    }

    /** Deterministic id of a derived message (e.g. invoice + "D7"), for idempotent queueing. */
    static UUID sourceId(UUID id, String suffix) {
        return UUID.nameUUIDFromBytes((id + "|" + suffix).getBytes(StandardCharsets.UTF_8));
    }

    static String money(BigDecimal value) {
        return new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(value == null ? BigDecimal.ZERO : value);
    }
}
