package com.schoolmanagement.finance.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A payment was confirmed and allocated (examinations re-checks exam eligibility; communications sends the
 * receipt SMS). {@code automatic} is true when it came from a payment gateway callback.
 */
public record PaymentConfirmedEvent(UUID schoolId, UUID paymentId, UUID studentId, BigDecimal amount,
                                    String receiptNumber, boolean automatic, Instant occurredAt) implements DomainEvent {
}
