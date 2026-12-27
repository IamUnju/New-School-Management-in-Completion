package com.schoolmanagement.students.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/** A student received an ACTIVE enrollment for an academic year (admission, re-admission or promotion). */
public record StudentEnrolledEvent(UUID schoolId, UUID studentId, UUID enrollmentId, UUID academicYearId,
                                   UUID classId, boolean boarder, Instant occurredAt) implements DomainEvent {
}
