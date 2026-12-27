package com.schoolmanagement.events.infrastructure.web;

import com.schoolmanagement.events.application.dto.EventDtos;
import com.schoolmanagement.events.application.usecase.AnnouncementsUseCase;
import com.schoolmanagement.events.application.usecase.EventsUseCase;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageRequests;
import com.schoolmanagement.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** School events, announcements, holidays and the calendar (EVENTS_VIEW to read, EVENTS_MANAGE to change). */
@RestController
@RequestMapping("/api/v1/events")
@Tag(name = "Events")
class EventsController {

    private static final String VIEW = "hasAuthority('EVENTS_VIEW')";
    private static final String MANAGE = "hasAuthority('EVENTS_MANAGE')";

    private final EventsUseCase events;
    private final AnnouncementsUseCase announcements;

    EventsController(EventsUseCase events, AnnouncementsUseCase announcements) {
        this.events = events;
        this.announcements = announcements;
    }

    @GetMapping("/calendar")
    @PreAuthorize(VIEW)
    @Operation(summary = "Events, holidays and examination days between two dates")
    ApiResponse<List<EventDtos.CalendarItem>> calendar(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.of(events.calendar(from, to));
    }

    @GetMapping
    @PreAuthorize(VIEW)
    ApiResponse<List<EventDtos.Event>> list(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.of(events.list(from, to));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    @Operation(summary = "Create an event; with notifyParents its audience gets an SMS")
    ApiResponse<EventDtos.Event> create(@Valid @RequestBody EventDtos.EventRequest request) {
        return ApiResponse.of(events.create(request));
    }

    @GetMapping("/{id}")
    @PreAuthorize(VIEW)
    ApiResponse<EventDtos.Event> get(@PathVariable UUID id) {
        return ApiResponse.of(events.get(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize(MANAGE)
    ApiResponse<EventDtos.Event> update(@PathVariable UUID id, @Valid @RequestBody EventDtos.EventRequest request) {
        return ApiResponse.of(events.update(id, request));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize(MANAGE)
    ApiResponse<EventDtos.Event> cancel(@PathVariable UUID id) {
        return ApiResponse.of(events.cancel(id));
    }

    @PostMapping("/{id}/participants")
    @PreAuthorize(MANAGE)
    ApiResponse<EventDtos.Event> invite(@PathVariable UUID id, @Valid @RequestBody EventDtos.ParticipantsRequest request) {
        return ApiResponse.of(events.invite(id, request.userIds()));
    }

    @DeleteMapping("/{id}/participants/{userId}")
    @PreAuthorize(MANAGE)
    ApiResponse<EventDtos.Event> removeParticipant(@PathVariable UUID id, @PathVariable UUID userId) {
        return ApiResponse.of(events.removeParticipant(id, userId));
    }

    @PutMapping("/{id}/participants/{userId}")
    @PreAuthorize(MANAGE)
    @Operation(summary = "Record a participant's response or attendance")
    ApiResponse<EventDtos.Event> setParticipant(@PathVariable UUID id, @PathVariable UUID userId,
                                                @Valid @RequestBody EventDtos.RespondRequest request) {
        return ApiResponse.of(events.setParticipantStatus(id, userId, request.status()));
    }

    @PostMapping("/{id}/respond")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "The signed-in invitee confirms or declines")
    ApiResponse<EventDtos.Event> respond(@PathVariable UUID id, @Valid @RequestBody EventDtos.RespondRequest request) {
        return ApiResponse.of(events.respond(id, request.status()));
    }

    // ---- announcements

    @GetMapping("/announcements")
    @PreAuthorize(VIEW)
    PageResponse<EventDtos.Announcement> announcements(Pageable pageable) {
        return (announcements.list(PageRequests.of(pageable, Set.of("createdAt", "publishedAt", "title"),
                Sort.by(Sort.Order.desc("createdAt")))));
    }

    @GetMapping("/announcements/active")
    @PreAuthorize(VIEW)
    ApiResponse<List<EventDtos.Announcement>> activeAnnouncements() {
        return ApiResponse.of(announcements.active());
    }

    @PostMapping("/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    @Operation(summary = "Create an announcement (publish=true publishes it at once; sendSms sends it to the audience)")
    ApiResponse<EventDtos.Announcement> createAnnouncement(@Valid @RequestBody EventDtos.AnnouncementRequest request,
                                                           @RequestParam(defaultValue = "false") boolean publish) {
        return ApiResponse.of(announcements.create(request, publish));
    }

    @PutMapping("/announcements/{id}")
    @PreAuthorize(MANAGE)
    ApiResponse<EventDtos.Announcement> updateAnnouncement(@PathVariable UUID id, @Valid @RequestBody EventDtos.AnnouncementRequest request) {
        return ApiResponse.of(announcements.update(id, request));
    }

    @PostMapping("/announcements/{id}/publish")
    @PreAuthorize(MANAGE)
    ApiResponse<EventDtos.Announcement> publishAnnouncement(@PathVariable UUID id) {
        return ApiResponse.of(announcements.publish(id));
    }

    @PostMapping("/announcements/{id}/withdraw")
    @PreAuthorize(MANAGE)
    ApiResponse<EventDtos.Announcement> withdrawAnnouncement(@PathVariable UUID id) {
        return ApiResponse.of(announcements.withdraw(id));
    }

    @DeleteMapping("/announcements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGE)
    void deleteAnnouncement(@PathVariable UUID id) {
        announcements.delete(id);
    }

    // ---- holidays

    @GetMapping("/holidays")
    @PreAuthorize(VIEW)
    ApiResponse<List<EventDtos.Holiday>> holidays() {
        return ApiResponse.of(events.holidays());
    }

    @PostMapping("/holidays")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(MANAGE)
    ApiResponse<EventDtos.Holiday> createHoliday(@Valid @RequestBody EventDtos.HolidayRequest request) {
        return ApiResponse.of(events.createHoliday(request));
    }

    @PutMapping("/holidays/{id}")
    @PreAuthorize(MANAGE)
    ApiResponse<EventDtos.Holiday> updateHoliday(@PathVariable UUID id, @Valid @RequestBody EventDtos.HolidayRequest request) {
        return ApiResponse.of(events.updateHoliday(id, request));
    }

    @DeleteMapping("/holidays/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(MANAGE)
    void deleteHoliday(@PathVariable UUID id) {
        events.deleteHoliday(id);
    }
}
