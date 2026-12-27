package com.schoolmanagement.finance.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A confirmed payment was reversed (examinations flags exam numbers for review). */
public record PaymentReversedEvent(UUID schoolId, UUID paymentId, UUID studentId, BigDecimal amount, String reason,
                                   Instant occurredAt) implements DomainEvent {
}
