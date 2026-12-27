package com.schoolmanagement.payroll.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A calculated payroll was approved for payment. */
public record PayrollApprovedEvent(UUID schoolId, UUID runId, String periodName, int employees, BigDecimal totalNet,
                                   UUID approvedBy, Instant occurredAt) implements DomainEvent {
}
