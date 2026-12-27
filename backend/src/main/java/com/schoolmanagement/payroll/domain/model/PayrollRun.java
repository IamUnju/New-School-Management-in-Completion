package com.schoolmanagement.payroll.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * The payroll of a period: DRAFT → CALCULATED (re-calculable) → APPROVED (by someone other than the person who
 * calculated it) → PAID. DRAFT or CALCULATED runs can be cancelled. Calculation and payment hold the run row lock.
 */
@Entity
@Table(schema = "payroll", name = "payroll_runs")
@AttributeOverride(name = "id", column = @Column(name = "payroll_run_id"))
@AuditedEntity
@Getter
public class PayrollRun extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false, updatable = false)
    private PayrollPeriod period;

    @Column(name = "run_number", nullable = false, updatable = false)
    private short runNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private RunStatus status;

    @Column(name = "processed_by")
    private UUID processedBy;

    @Column(name = "calculated_at")
    private OffsetDateTime calculatedAt;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "paid_by")
    private UUID paidBy;

    @Column(name = "paid_at")
    private OffsetDateTime paidAt;

    @Column(name = "payment_date")
    private LocalDate paymentDate;

    @Column(name = "payment_reference")
    private String paymentReference;

    @Column(name = "notes")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected PayrollRun() {
    }

    public PayrollRun(PayrollPeriod period, int runNumber, OffsetDateTime now) {
        if (!period.open()) {
            throw new BusinessRuleViolationException("PERIOD_CLOSED", "This pay period is closed.");
        }
        this.period = Objects.requireNonNull(period);
        this.runNumber = (short) runNumber;
        this.status = RunStatus.DRAFT;
        this.createdAt = now;
    }

    public boolean calculable() {
        return status == RunStatus.DRAFT || status == RunStatus.CALCULATED;
    }

    public void calculated(UUID by, OffsetDateTime now) {
        if (!calculable()) {
            throw new BusinessRuleViolationException("RUN_LOCKED", "An approved or paid payroll cannot be recalculated.");
        }
        this.status = RunStatus.CALCULATED;
        this.processedBy = by;
        this.calculatedAt = now;
    }

    /** Checks that the user may approve now (calculated, and not by the person who calculated it). */
    public void checkApprover(UUID by) {
        if (status != RunStatus.CALCULATED) {
            throw new BusinessRuleViolationException("INVALID_STATUS_CHANGE", "Only a calculated payroll can be approved.");
        }
        if (by.equals(processedBy)) {
            throw new BusinessRuleViolationException("SAME_PERSON", "The person who calculated the payroll cannot approve it.");
        }
    }

    public void approve(UUID by, OffsetDateTime now) {
        if (status != RunStatus.CALCULATED) {
            throw new BusinessRuleViolationException("INVALID_STATUS_CHANGE", "Only a calculated payroll can be approved.");
        }
        if (by.equals(processedBy)) {
            throw new BusinessRuleViolationException("SAME_PERSON", "The person who calculated the payroll cannot approve it.");
        }
        this.status = RunStatus.APPROVED;
        this.approvedBy = by;
        this.approvedAt = now;
    }

    /** Sends an approved payroll back for recalculation. */
    public void reopen() {
        if (status != RunStatus.APPROVED) {
            throw new BusinessRuleViolationException("INVALID_STATUS_CHANGE", "Only an approved, unpaid payroll can be sent back.");
        }
        this.status = RunStatus.CALCULATED;
        this.approvedBy = null;
        this.approvedAt = null;
    }

    public void paid(UUID by, LocalDate date, String reference, OffsetDateTime now) {
        if (status != RunStatus.APPROVED) {
            throw new BusinessRuleViolationException("INVALID_STATUS_CHANGE", "Only an approved payroll can be paid.");
        }
        if (date == null) {
            throw new BusinessRuleViolationException("DATE_REQUIRED", "Give the payment date.");
        }
        this.status = RunStatus.PAID;
        this.paidBy = by;
        this.paidAt = now;
        this.paymentDate = date;
        this.paymentReference = reference == null || reference.isBlank() ? null : reference.trim();
        period.close();
    }

    public void cancel(String reason) {
        if (!calculable()) {
            throw new BusinessRuleViolationException("RUN_LOCKED", "An approved or paid payroll cannot be cancelled.");
        }
        this.status = RunStatus.CANCELLED;
        this.notes = reason == null || reason.isBlank() ? null : reason.trim();
    }
}
