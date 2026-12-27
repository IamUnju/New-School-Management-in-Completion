package com.schoolmanagement.students.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A student was marked ABSENT for a day (communications notifies the primary contact). */
public record StudentAbsentEvent(UUID schoolId, UUID studentId, UUID classId, LocalDate date, Instant occurredAt)
        implements DomainEvent {
}
