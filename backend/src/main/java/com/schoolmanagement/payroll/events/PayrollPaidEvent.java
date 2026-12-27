package com.schoolmanagement.payroll.events;

import com.schoolmanagement.shared.domain.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * A payroll was paid. Carries the totals accounting needs for the journal (Dr salary expense / employer contributions,
 * Cr bank and statutory liabilities): gross, net, and the total of every component by code. Communications notifies
 * each employee.
 */
public record PayrollPaidEvent(UUID schoolId, UUID runId, String periodName, LocalDate paymentDate, String reference,
                               int employees, BigDecimal totalGross, BigDecimal totalDeductions, BigDecimal totalNet,
                               BigDecimal totalEmployerContributions, Map<String, BigDecimal> totalsByComponent,
                               Instant occurredAt) implements DomainEvent {
}
