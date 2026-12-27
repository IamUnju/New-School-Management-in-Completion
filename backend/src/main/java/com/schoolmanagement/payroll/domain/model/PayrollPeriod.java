package com.schoolmanagement.payroll.domain.model;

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
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;

/** A pay month. Closes when its payroll is paid. */
@Entity
@Table(schema = "payroll", name = "payroll_periods")
@AttributeOverride(name = "id", column = @Column(name = "period_id"))
@Getter
public class PayrollPeriod extends TenantOwnedEntity {

    @Column(name = "period_name", nullable = false)
    private String name;

    @Column(name = "start_date", nullable = false, updatable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false, updatable = false)
    private LocalDate endDate;

    @Column(name = "working_days", nullable = false)
    private short workingDays;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PeriodStatus status;

    protected PayrollPeriod() {
    }

    public PayrollPeriod(YearMonth month, int workingDays) {
        this.startDate = month.atDay(1);
        this.endDate = month.atEndOfMonth();
        this.name = month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear();
        this.status = PeriodStatus.OPEN;
        changeWorkingDays(workingDays);
    }

    public void changeWorkingDays(int days) {
        if (status == PeriodStatus.CLOSED) {
            throw new BusinessRuleViolationException("PERIOD_CLOSED", "This pay period is closed.");
        }
        if (days < 1 || days > 31) {
            throw new BusinessRuleViolationException("INVALID_WORKING_DAYS", "Working days must be between 1 and 31.");
        }
        this.workingDays = (short) days;
    }

    public void close() {
        this.status = PeriodStatus.CLOSED;
    }

    public boolean open() {
        return status == PeriodStatus.OPEN;
    }
}
