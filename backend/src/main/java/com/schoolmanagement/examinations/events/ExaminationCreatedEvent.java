package com.schoolmanagement.examinations.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.util.UUID;

public record ExaminationCreatedEvent(UUID schoolId, UUID examinationId, String name, UUID termId, Instant occurredAt)
        implements DomainEvent {
}
