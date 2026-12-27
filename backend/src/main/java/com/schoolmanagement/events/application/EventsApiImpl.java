package com.schoolmanagement.events.application;

import com.schoolmanagement.events.EventsApi;
import com.schoolmanagement.events.domain.model.Announcement;
import com.schoolmanagement.events.domain.model.Audience;
import com.schoolmanagement.events.domain.model.SchoolEvent;
import com.schoolmanagement.events.domain.repository.AnnouncementRepository;
import com.schoolmanagement.events.domain.repository.SchoolEventRepository;
import com.schoolmanagement.events.domain.repository.SchoolHolidayRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class EventsApiImpl implements EventsApi {

    private static final ZoneId ZONE = ZoneId.of("Africa/Dar_es_Salaam");

    private final SchoolEventRepository events;
    private final AnnouncementRepository announcements;
    private final SchoolHolidayRepository holidays;
    private final Clock clock;

    EventsApiImpl(SchoolEventRepository events, AnnouncementRepository announcements, SchoolHolidayRepository holidays, Clock clock) {
        this.events = events;
        this.announcements = announcements;
        this.holidays = holidays;
        this.clock = clock;
    }

    @Override
    public Optional<EventInfo> findEvent(UUID eventId) {
        return events.findDetailed(eventId).map(EventsApiImpl::info);
    }

    @Override
    public Optional<AnnouncementInfo> findAnnouncement(UUID announcementId) {
        return announcements.findDetailed(announcementId).map(EventsApiImpl::info);
    }

    @Override
    public List<EventInfo> eventsStartingBetween(OffsetDateTime from, OffsetDateTime to) {
        return events.findOverlapping(from, to).stream()
                .filter(e -> !e.cancelled() && !e.getStart().isBefore(from) && e.getStart().isBefore(to))
                .map(EventsApiImpl::info).toList();
    }

    @Override
    public List<HolidayInfo> holidays(LocalDate from, LocalDate to) {
        return holidays.findOverlapping(from, to).stream()
                .map(h -> new HolidayInfo(h.getId(), h.getName(), h.getStartDate(), h.getEndDate())).toList();
    }

    @Override
    public List<EventInfo> eventsFor(Viewer viewer, LocalDate from, LocalDate to) {
        return events.findOverlapping(from.atStartOfDay(ZONE).toOffsetDateTime(), to.plusDays(1).atStartOfDay(ZONE).toOffsetDateTime())
                .stream().filter(e -> !e.cancelled() && visible(e.audienceList(), viewer)).map(EventsApiImpl::info).toList();
    }

    @Override
    public List<AnnouncementInfo> activeAnnouncementsFor(Viewer viewer) {
        return announcements.findActive(OffsetDateTime.now(clock)).stream().filter(a -> visible(a.audienceList(), viewer))
                .map(EventsApiImpl::info).toList();
    }

    private static boolean visible(List<Audience> audiences, Viewer v) {
        return audiences.stream().anyMatch(a -> a.includes(v.staff(), v.parentOrStudent(), v.classIds(), v.gradeLevelIds()));
    }

    private static List<AudienceInfo> audiences(List<Audience> list) {
        return list.stream().map(a -> new AudienceInfo(a.type().name(), a.classId(), a.gradeLevelId())).toList();
    }

    private static EventInfo info(SchoolEvent e) {
        return new EventInfo(e.getId(), e.getTitle(), e.getDescription(), e.getType(), e.getStart(), e.getEnd(), e.isAllDay(),
                e.getLocation(), e.isNotifyParents(), e.getStatus().name(), audiences(e.audienceList()));
    }

    private static AnnouncementInfo info(Announcement a) {
        return new AnnouncementInfo(a.getId(), a.getTitle(), a.getContent(), a.getPublishedAt(), a.getExpiresAt(), a.isSendSms(),
                audiences(a.audienceList()));
    }
}
