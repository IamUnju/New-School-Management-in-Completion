package com.schoolmanagement.events.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** A school event (meeting, sports day, trip, graduation, opening/closing day …) with its audiences and participants. */
@Entity
@Table(schema = "events", name = "school_events")
@AttributeOverride(name = "id", column = @Column(name = "event_id"))
@AuditedEntity
@Getter
public class SchoolEvent extends TenantOwnedEntity {

    public static final List<String> TYPES = List.of("MEETING", "SPORTS", "TRIP", "GRADUATION", "EXAM", "OPENING", "CLOSING",
            "CULTURAL", "RELIGIOUS", "OTHER");

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description")
    private String description;

    @Column(name = "event_type", nullable = false)
    private String type;

    @Column(name = "start_datetime", nullable = false)
    private OffsetDateTime start;

    @Column(name = "end_datetime")
    private OffsetDateTime end;

    @Column(name = "location")
    private String location;

    @Column(name = "notify_parents", nullable = false)
    private boolean notifyParents;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "all_day", nullable = false)
    private boolean allDay;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private EventStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EventAudience> audiences = new ArrayList<>();

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EventParticipant> participants = new ArrayList<>();

    protected SchoolEvent() {
    }

    public SchoolEvent(UUID createdBy, OffsetDateTime now) {
        this.createdBy = createdBy;
        this.createdAt = now;
        this.status = EventStatus.SCHEDULED;
    }

    public void describe(String title, String description, String type, OffsetDateTime start, OffsetDateTime end, boolean allDay,
                         String location, boolean notifyParents, List<Audience> newAudiences) {
        if (status == EventStatus.CANCELLED) {
            throw new BusinessRuleViolationException("EVENT_CANCELLED", "A cancelled event cannot be changed.");
        }
        if (end != null && end.isBefore(start)) {
            throw new BusinessRuleViolationException("EVENT_DATES", "The event ends before it starts.");
        }
        if (newAudiences == null || newAudiences.isEmpty()) {
            throw new BusinessRuleViolationException("AUDIENCE", "Choose at least one audience.");
        }
        String normalisedType = type == null ? "OTHER" : type.trim().toUpperCase();
        if (!TYPES.contains(normalisedType)) {
            throw new BusinessRuleViolationException("EVENT_TYPE", "Unknown event type " + type + ".");
        }
        this.title = title.trim();
        this.description = description == null || description.isBlank() ? null : description.trim();
        this.type = normalisedType;
        this.start = start;
        this.end = end;
        this.allDay = allDay;
        this.location = location == null || location.isBlank() ? null : location.trim();
        this.notifyParents = notifyParents;
        audiences.clear();
        newAudiences.stream().distinct().forEach(a -> audiences.add(new EventAudience(this, a)));
    }

    public void cancel() {
        if (status == EventStatus.CANCELLED) {
            throw new BusinessRuleViolationException("EVENT_CANCELLED", "The event is already cancelled.");
        }
        status = EventStatus.CANCELLED;
    }

    public boolean cancelled() {
        return status == EventStatus.CANCELLED;
    }

    public void invite(UUID userId) {
        if (participants.stream().noneMatch(p -> p.getUserId().equals(userId))) {
            participants.add(new EventParticipant(this, userId));
        }
    }

    public void removeParticipant(UUID userId) {
        participants.removeIf(p -> p.getUserId().equals(userId));
    }

    public void respond(UUID userId, ParticipantStatus status) {
        participant(userId).orElseThrow(() -> new BusinessRuleViolationException("NOT_INVITED", "This person is not invited."))
                .setStatus(status);
    }

    public Optional<EventParticipant> participant(UUID userId) {
        return participants.stream().filter(p -> p.getUserId().equals(userId)).findFirst();
    }

    public List<Audience> audienceList() {
        return audiences.stream().map(EventAudience::toAudience).toList();
    }

    public List<EventParticipant> getParticipants() {
        return Collections.unmodifiableList(participants);
    }
}
