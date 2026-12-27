package com.schoolmanagement.events.application.dto;

import com.schoolmanagement.events.domain.model.AudienceType;
import com.schoolmanagement.events.domain.model.ParticipantStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Requests and responses of the events API. */
public final class EventDtos {

    private EventDtos() {
    }

    public record AudienceDto(@NotNull AudienceType type, UUID classId, UUID gradeLevelId, String label) {
    }

    public record EventRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 4000) String description,
            @NotBlank @Size(max = 50) String type,
            @NotNull OffsetDateTime start,
            OffsetDateTime end,
            Boolean allDay,
            @Size(max = 200) String location,
            Boolean notifyParents,
            @NotEmpty @Size(max = 20) List<@Valid AudienceDto> audiences) {
    }

    public record ParticipantsRequest(@NotEmpty @Size(max = 500) List<@NotNull UUID> userIds) {
    }

    public record RespondRequest(@NotNull ParticipantStatus status) {
    }

    public record Participant(UUID userId, String name, String status) {
    }

    public record Event(UUID id, String title, String description, String type, OffsetDateTime start, OffsetDateTime end,
                        boolean allDay, String location, boolean notifyParents, String status, List<AudienceDto> audiences,
                        String createdByName, OffsetDateTime createdAt, List<Participant> participants) {
    }

    public record AnnouncementRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 4000) String content,
            OffsetDateTime expiresAt,
            Boolean sendSms,
            @NotEmpty @Size(max = 20) List<@Valid AudienceDto> audiences) {
    }

    /** @param state DRAFT, ACTIVE or EXPIRED */
    public record Announcement(UUID id, String title, String content, OffsetDateTime publishedAt, OffsetDateTime expiresAt,
                               boolean sendSms, String state, List<AudienceDto> audiences, String createdByName,
                               OffsetDateTime createdAt) {
    }

    public record HolidayRequest(@NotBlank @Size(max = 150) String name, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {
    }

    public record Holiday(UUID id, String name, LocalDate startDate, LocalDate endDate) {
    }

    /** @param kind EVENT, HOLIDAY or EXAM */
    public record CalendarItem(String kind, UUID id, String title, String type, OffsetDateTime start, OffsetDateTime end,
                               LocalDate startDate, LocalDate endDate, boolean allDay, String location, String status) {
    }
}
