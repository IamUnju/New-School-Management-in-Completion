package com.schoolmanagement.finance.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** An invoice was issued to a student (communications sends the fee SMS). */
public record InvoiceIssuedEvent(UUID schoolId, UUID invoiceId, UUID studentId, String invoiceNumber,
                                 BigDecimal totalAmount, LocalDate dueDate, UUID academicYearId, UUID termId,
                                 Instant occurredAt) implements DomainEvent {
}
