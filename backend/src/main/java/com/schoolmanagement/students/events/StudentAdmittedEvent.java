package com.schoolmanagement.students.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/** A new student was admitted (finance opens a fee account with a control number). */
public record StudentAdmittedEvent(UUID schoolId, UUID studentId, String admissionNumber, Instant occurredAt)
        implements DomainEvent {
}
