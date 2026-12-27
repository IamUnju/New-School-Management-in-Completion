package com.schoolmanagement.events.application.usecase;

import com.schoolmanagement.events.application.dto.EventDtos;
import com.schoolmanagement.events.domain.model.SchoolEvent;
import com.schoolmanagement.events.domain.model.SchoolHoliday;
import com.schoolmanagement.events.domain.repository.SchoolEventRepository;
import com.schoolmanagement.events.domain.repository.SchoolHolidayRepository;
import com.schoolmanagement.events.events.EventCreatedEvent;
import com.schoolmanagement.examinations.ExaminationsApi;
import com.schoolmanagement.identity.IdentityApi;
import com.schoolmanagement.identity.UserAccountSummary;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import com.schoolmanagement.shared.security.CurrentUser;
import com.schoolmanagement.shared.security.tenant.TenantContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** School events (with audiences and participants), holidays and the combined calendar. */
@Service
public class EventsUseCase {

    static final ZoneId ZONE = ZoneId.of("Africa/Dar_es_Salaam");
    private static final int MAX_CALENDAR_DAYS = 400;

    private final SchoolEventRepository events;
    private final SchoolHolidayRepository holidays;
    private final AudienceLabels audiences;
    private final ExaminationsApi examinations;
    private final IdentityApi identity;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    public EventsUseCase(SchoolEventRepository events, SchoolHolidayRepository holidays, AudienceLabels audiences,
                         ExaminationsApi examinations, IdentityApi identity, ApplicationEventPublisher publisher, Clock clock) {
        this.events = events;
        this.holidays = holidays;
        this.audiences = audiences;
        this.examinations = examinations;
        this.identity = identity;
        this.publisher = publisher;
        this.clock = clock;
    }

    // ---- events

    @Transactional
    public EventDtos.Event create(EventDtos.EventRequest request) {
        SchoolEvent event = new SchoolEvent(CurrentUser.userId(), OffsetDateTime.now(clock));
        describe(event, request);
        events.saveAndFlush(event);
        publisher.publishEvent(new EventCreatedEvent(TenantContext.requireSchoolId(), event.getId(), event.getTitle(),
                event.getStart(), event.isNotifyParents(), clock.instant()));
        return toDto(event, true);
    }

    @Transactional
    public EventDtos.Event update(UUID id, EventDtos.EventRequest request) {
        SchoolEvent event = require(id);
        describe(event, request);
        return toDto(event, true);
    }

    private void describe(SchoolEvent event, EventDtos.EventRequest r) {
        event.describe(r.title(), r.description(), r.type(), r.start(), r.end(), Boolean.TRUE.equals(r.allDay()), r.location(), Boolean.TRUE.equals(r.notifyParents()),
                audiences.toAudiences(r.audiences()));
    }

    @Transactional
    public EventDtos.Event cancel(UUID id) {
        SchoolEvent event = require(id);
        event.cancel();
        return toDto(event, true);
    }

    @Transactional(readOnly = true)
    public EventDtos.Event get(UUID id) {
        return toDto(require(id), true);
    }

    /** Events overlapping the dates (inclusive). */
    @Transactional(readOnly = true)
    public List<EventDtos.Event> list(LocalDate from, LocalDate to) {
        checkRange(from, to);
        return events.findOverlapping(from.atStartOfDay(ZONE).toOffsetDateTime(), to.plusDays(1).atStartOfDay(ZONE).toOffsetDateTime())
                .stream().map(e -> toDto(e, false)).toList();
    }

    @Transactional
    public EventDtos.Event invite(UUID id, List<UUID> userIds) {
        SchoolEvent event = require(id);
        if (event.cancelled()) {
            throw new BusinessRuleViolationException("EVENT_CANCELLED", "The event is cancelled.");
        }
        for (UUID userId : userIds) {
            identity.findUser(userId).orElseThrow(() -> new ResourceNotFoundException("User", userId));
            event.invite(userId);
        }
        return toDto(event, true);
    }

    @Transactional
    public EventDtos.Event removeParticipant(UUID id, UUID userId) {
        SchoolEvent event = require(id);
        event.removeParticipant(userId);
        return toDto(event, true);
    }

    /** The organiser records attendance or a response for a participant. */
    @Transactional
    public EventDtos.Event setParticipantStatus(UUID id, UUID userId, com.schoolmanagement.events.domain.model.ParticipantStatus status) {
        SchoolEvent event = require(id);
        event.respond(userId, status);
        return toDto(event, true);
    }

    /** The signed-in invitee confirms or declines. */
    @Transactional
    public EventDtos.Event respond(UUID id, com.schoolmanagement.events.domain.model.ParticipantStatus status) {
        if (status == com.schoolmanagement.events.domain.model.ParticipantStatus.ATTENDED
                || status == com.schoolmanagement.events.domain.model.ParticipantStatus.INVITED) {
            throw new BusinessRuleViolationException("RESPONSE", "Confirm or decline the invitation.");
        }
        SchoolEvent event = require(id);
        event.respond(CurrentUser.userId(), status);
        return toDto(event, true);
    }

    // ---- holidays

    @Transactional(readOnly = true)
    public List<EventDtos.Holiday> holidays() {
        return holidays.findAllNewestFirst().stream().map(EventsUseCase::toDto).toList();
    }

    @Transactional
    public EventDtos.Holiday createHoliday(EventDtos.HolidayRequest r) {
        return toDto(holidays.saveAndFlush(new SchoolHoliday(r.name(), r.startDate(), r.endDate())));
    }

    @Transactional
    public EventDtos.Holiday updateHoliday(UUID id, EventDtos.HolidayRequest r) {
        SchoolHoliday holiday = holidays.findById(id).orElseThrow(() -> new ResourceNotFoundException("Holiday", id));
        holiday.update(r.name(), r.startDate(), r.endDate());
        return toDto(holiday);
    }

    @Transactional
    public void deleteHoliday(UUID id) {
        holidays.delete(holidays.findById(id).orElseThrow(() -> new ResourceNotFoundException("Holiday", id)));
    }

    // ---- calendar

    /** Events, holidays and examination days between the dates, in date order. */
    @Transactional(readOnly = true)
    public List<EventDtos.CalendarItem> calendar(LocalDate from, LocalDate to) {
        checkRange(from, to);
        List<EventDtos.CalendarItem> items = new ArrayList<>();
        for (EventDtos.Event e : list(from, to)) {
            items.add(new EventDtos.CalendarItem("EVENT", e.id(), e.title(), e.type(), e.start(), e.end(),
                    e.start().atZoneSameInstant(ZONE).toLocalDate(), e.end() == null ? null : e.end().atZoneSameInstant(ZONE).toLocalDate(),
                    e.allDay(), e.location(), e.status()));
        }
        for (SchoolHoliday h : holidays.findOverlapping(from, to)) {
            items.add(new EventDtos.CalendarItem("HOLIDAY", h.getId(), h.getName(), "HOLIDAY", null, null, h.getStartDate(),
                    h.getEndDate(), true, null, null));
        }
        // one item per examination per day ("Terminal 2026 — 4 papers")
        Map<String, List<ExaminationsApi.ScheduledPaper>> byExamDay = new LinkedHashMap<>();
        for (ExaminationsApi.ScheduledPaper p : examinations.schedulesBetween(from, to)) {
            byExamDay.computeIfAbsent(p.examinationId() + "|" + p.date(), k -> new ArrayList<>()).add(p);
        }
        byExamDay.values().forEach(papers -> {
            ExaminationsApi.ScheduledPaper first = papers.get(0);
            OffsetDateTime start = first.date().atTime(papers.stream().map(ExaminationsApi.ScheduledPaper::startTime)
                    .min(Comparator.naturalOrder()).orElseThrow()).atZone(ZONE).toOffsetDateTime();
            OffsetDateTime end = first.date().atTime(papers.stream().map(ExaminationsApi.ScheduledPaper::endTime)
                    .max(Comparator.naturalOrder()).orElseThrow()).atZone(ZONE).toOffsetDateTime();
            items.add(new EventDtos.CalendarItem("EXAM", first.examinationId(), first.examinationName() + " — " + papers.size()
                    + (papers.size() == 1 ? " paper" : " papers"), "EXAM", start, end, first.date(), first.date(), false, null, null));
        });
        items.sort(Comparator.comparing(EventDtos.CalendarItem::startDate)
                .thenComparing(i -> i.start() == null ? OffsetDateTime.MIN : i.start()));
        return items;
    }

    private static void checkRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new BusinessRuleViolationException("CALENDAR_DATES", "Give a start date and an end date after it.");
        }
        if (from.plusDays(MAX_CALENDAR_DAYS).isBefore(to)) {
            throw new BusinessRuleViolationException("CALENDAR_RANGE", "Ask for at most " + MAX_CALENDAR_DAYS + " days at a time.");
        }
    }

    SchoolEvent require(UUID id) {
        return events.findDetailed(id).orElseThrow(() -> new ResourceNotFoundException("Event", id));
    }

    EventDtos.Event toDto(SchoolEvent e, boolean withParticipants) {
        List<EventDtos.Participant> participants = withParticipants ? e.getParticipants().stream()
                .map(p -> new EventDtos.Participant(p.getUserId(), identity.findUser(p.getUserId())
                        .map(UserAccountSummary::displayName).orElse(""), p.getStatus().name())).toList() : List.of();
        String createdBy = e.getCreatedBy() == null ? null
                : identity.findUser(e.getCreatedBy()).map(UserAccountSummary::displayName).orElse(null);
        return new EventDtos.Event(e.getId(), e.getTitle(), e.getDescription(), e.getType(), e.getStart(), e.getEnd(), e.isAllDay(),
                e.getLocation(), e.isNotifyParents(), e.getStatus().name(), audiences.toDtos(e.audienceList()), createdBy,
                e.getCreatedAt(), participants);
    }

    static EventDtos.Holiday toDto(SchoolHoliday h) {
        return new EventDtos.Holiday(h.getId(), h.getName(), h.getStartDate(), h.getEndDate());
    }
}
