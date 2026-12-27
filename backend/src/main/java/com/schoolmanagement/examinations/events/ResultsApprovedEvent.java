package com.schoolmanagement.examinations.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/** The results of one class in an examination were approved. */
public record ResultsApprovedEvent(UUID schoolId, UUID examinationId, UUID classId, int reportCards, UUID approvedBy,
                                   Instant occurredAt) implements DomainEvent {
}
