package com.schoolmanagement.examinations.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/** A student received an examination number (communications sends the SMS to the primary contact). */
public record ExaminationNumberIssuedEvent(UUID schoolId, UUID examinationId, String examinationName,
                                           UUID examinationNumberId, UUID studentId, String examinationNumber,
                                           String issuedVia, Instant occurredAt) implements DomainEvent {
}
