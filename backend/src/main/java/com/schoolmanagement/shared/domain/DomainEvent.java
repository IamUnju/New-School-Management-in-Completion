package com.schoolmanagement.shared.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Marker for domain events published between modules via Spring Modulith.
 * Implementations are immutable records placed in a module's public {@code events} package.
 * Listeners must be idempotent: the event publication registry may redeliver an event.
 */
public interface DomainEvent {

    /** School (tenant) the event belongs to. */
    UUID schoolId();

    /** When the event occurred. */
    Instant occurredAt();
}
