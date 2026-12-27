package com.schoolmanagement.examinations.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/** A teacher submitted the marks of an assessment (examinationId set for a main-examination paper). */
public record MarksSubmittedEvent(UUID schoolId, UUID assessmentId, UUID classSubjectId, UUID termId, UUID examinationId,
                                  int marks, UUID submittedBy, Instant occurredAt) implements DomainEvent {
}
