package com.schoolmanagement.examinations.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/**
 * The results of an examination were published: parents and students can now see them (communications sends one SMS
 * per report card, reading the cards through {@code ExaminationsApi#publishedReportCards}).
 */
public record ResultsPublishedEvent(UUID schoolId, UUID examinationId, String examinationName, int reportCards,
                                    UUID publishedBy, Instant occurredAt) implements DomainEvent {
}
