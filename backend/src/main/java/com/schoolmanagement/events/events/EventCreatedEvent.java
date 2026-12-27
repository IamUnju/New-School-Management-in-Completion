package com.schoolmanagement.events.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

/** A school event was created (communications notifies its audience when {@code notifyParents}). */
public record EventCreatedEvent(UUID schoolId, UUID eventId, String title, OffsetDateTime start, boolean notifyParents,
                                Instant occurredAt) implements DomainEvent {
}
