package com.schoolmanagement.accounting.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.UUID;

/** An accounting period (normally a calendar month). A closed period rejects new postings. */
@Entity
@Table(schema = "accounting", name = "financial_periods")
@AttributeOverride(name = "id", column = @Column(name = "period_id"))
@AuditedEntity
@Getter
public class FinancialPeriod extends TenantOwnedEntity {

    @Column(name = "period_name", nullable = false)
    private String name;

    @Column(name = "start_date", nullable = false, updatable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false, updatable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PeriodStatus status;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Column(name = "closed_by")
    private UUID closedBy;

    protected FinancialPeriod() {
    }

    public FinancialPeriod(String name, LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new BusinessRuleViolationException("PERIOD_DATES", "The period ends before it starts.");
        }
        this.name = name;
        this.startDate = startDate;
        this.endDate = endDate;
        this.status = PeriodStatus.OPEN;
    }

    /** The calendar month containing the date, e.g. "November 2026". */
    public static FinancialPeriod monthOf(LocalDate date) {
        LocalDate start = date.withDayOfMonth(1);
        String name = start.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + start.getYear();
        return new FinancialPeriod(name, start, start.plusMonths(1).minusDays(1));
    }

    public boolean contains(LocalDate date) {
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }

    public boolean isOpen() {
        return status == PeriodStatus.OPEN;
    }

    public void close(UUID by, OffsetDateTime at) {
        if (!isOpen()) {
            throw new BusinessRuleViolationException("PERIOD_CLOSED", "The period " + name + " is already closed.");
        }
        status = PeriodStatus.CLOSED;
        closedBy = by;
        closedAt = at;
    }

    public void reopen() {
        if (isOpen()) {
            throw new BusinessRuleViolationException("PERIOD_OPEN", "The period " + name + " is already open.");
        }
        status = PeriodStatus.OPEN;
        closedBy = null;
        closedAt = null;
    }

    public void rename(String newName) {
        this.name = newName.trim();
    }
}
