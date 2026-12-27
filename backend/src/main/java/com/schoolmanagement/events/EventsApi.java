package com.schoolmanagement.events;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Public API of the events module. Works on the current school. */
public interface EventsApi {

    Optional<EventInfo> findEvent(UUID eventId);

    Optional<AnnouncementInfo> findAnnouncement(UUID announcementId);

    /** Scheduled (not cancelled) events starting between the two instants (reminders). */
    List<EventInfo> eventsStartingBetween(OffsetDateTime from, OffsetDateTime to);

    /** Holidays overlapping the dates. */
    List<HolidayInfo> holidays(LocalDate from, LocalDate to);

    /** Scheduled events and active announcements a parent/student viewer may see (portal). */
    List<EventInfo> eventsFor(Viewer viewer, LocalDate from, LocalDate to);

    List<AnnouncementInfo> activeAnnouncementsFor(Viewer viewer);

    /** @param type ALL, PARENTS, STAFF, STUDENTS, CLASS or GRADE_LEVEL */
    record AudienceInfo(String type, UUID classId, UUID gradeLevelId) {
    }

    record EventInfo(UUID id, String title, String description, String type, OffsetDateTime start, OffsetDateTime end,
                     boolean allDay, String location, boolean notifyParents, String status, List<AudienceInfo> audiences) {
    }

    record AnnouncementInfo(UUID id, String title, String content, OffsetDateTime publishedAt, OffsetDateTime expiresAt,
                            boolean sendSms, List<AudienceInfo> audiences) {
    }

    record HolidayInfo(UUID id, String name, LocalDate startDate, LocalDate endDate) {
    }

    /** Who is looking: staff, or a parent/student with the classes and grade levels of their children/themselves. */
    record Viewer(boolean staff, boolean parentOrStudent, Set<UUID> classIds, Set<UUID> gradeLevelIds) {
    }
}
