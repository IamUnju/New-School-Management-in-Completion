package com.schoolmanagement.accounting.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** An expense (or part of it) was paid and posted to the ledger. */
public record ExpensePaidEvent(UUID schoolId, UUID expenseId, UUID paymentId, BigDecimal amount, LocalDate paymentDate,
                               UUID journalId, Instant occurredAt) implements DomainEvent {
}
