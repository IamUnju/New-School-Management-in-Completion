package com.schoolmanagement.core.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * A new school was onboarded. Other modules listen to create their per-school defaults
 * (grading systems, fee categories, chart of accounts, message templates ...).
 *
 * @param educationLevelCodes the levels the school offers (PRE_PRIMARY, PRIMARY, O_LEVEL, A_LEVEL)
 */
public record SchoolRegisteredEvent(UUID schoolId, String schoolCode, Set<String> educationLevelCodes,
                                    Instant occurredAt) implements DomainEvent {
}
