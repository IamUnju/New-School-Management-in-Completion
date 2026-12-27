package com.schoolmanagement.events.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/** An announcement was published (communications sends it by SMS when {@code sendSms}). */
public record AnnouncementPublishedEvent(UUID schoolId, UUID announcementId, boolean sendSms, Instant occurredAt) implements DomainEvent {
}
