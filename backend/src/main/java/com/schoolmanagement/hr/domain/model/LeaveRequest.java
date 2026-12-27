package com.schoolmanagement.hr.domain.model;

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
 * A leave request in working days. PENDING → APPROVED / REJECTED by someone other than the employee;
 * PENDING or APPROVED leave that has not started yet can be CANCELLED.
 */
@Entity
@Table(schema = "hr", name = "employee_leave_requests")
@AttributeOverride(name = "id", column = @Column(name = "leave_request_id"))
@AuditedEntity
@Getter
public class LeaveRequest extends TenantOwnedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "leave_type_id", nullable = false, updatable = false)
    private LeaveType leaveType;

    @Column(name = "start_date", nullable = false, updatable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false, updatable = false)
    private LocalDate endDate;

    @Column(name = "days", nullable = false, updatable = false)
    private short days;

    @Column(name = "reason")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false)
    private LeaveStatus status;

    @Column(name = "requested_by")
    private UUID requestedBy;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private OffsetDateTime requestedAt;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;

    @Column(name = "decision_note")
    private String decisionNote;

    protected LeaveRequest() {
    }

    public LeaveRequest(UUID employeeId, LeaveType type, LocalDate start, LocalDate end, int workingDays, String reason,
                        UUID requestedBy, OffsetDateTime now) {
        if (start == null || end == null || end.isBefore(start)) {
            throw new BusinessRuleViolationException("INVALID_DATES", "The leave must end on or after its first day.");
        }
        if (workingDays <= 0) {
            throw new BusinessRuleViolationException("NO_WORKING_DAYS", "The chosen dates contain no working day.");
        }
        if (!type.isActive()) {
            throw new BusinessRuleViolationException("LEAVE_TYPE_INACTIVE", "This kind of leave is no longer offered.");
        }
        this.employeeId = Objects.requireNonNull(employeeId);
        this.leaveType = type;
        this.startDate = start;
        this.endDate = end;
        this.days = (short) workingDays;
        this.reason = reason == null || reason.isBlank() ? null : reason.trim();
        this.status = LeaveStatus.PENDING;
        this.requestedBy = requestedBy;
        this.requestedAt = now;
    }

    public void approve(UUID by, String note, OffsetDateTime now) {
        decide(LeaveStatus.APPROVED, by, note, now);
    }

    public void reject(UUID by, String note, OffsetDateTime now) {
        if (note == null || note.isBlank()) {
            throw new BusinessRuleViolationException("REASON_REQUIRED", "Say why the leave is not approved.");
        }
        decide(LeaveStatus.REJECTED, by, note, now);
    }

    private void decide(LeaveStatus decision, UUID by, String note, OffsetDateTime now) {
        if (status != LeaveStatus.PENDING) {
            throw new BusinessRuleViolationException("LEAVE_DECIDED", "This request has already been decided.");
        }
        this.status = decision;
        this.decidedBy = by;
        this.decidedAt = now;
        this.decisionNote = note == null || note.isBlank() ? null : note.trim();
    }

    public void cancel(LocalDate today) {
        if (status != LeaveStatus.PENDING && status != LeaveStatus.APPROVED) {
            throw new BusinessRuleViolationException("LEAVE_DECIDED", "Only pending or approved leave can be cancelled.");
        }
        if (status == LeaveStatus.APPROVED && !today.isBefore(startDate)) {
            throw new BusinessRuleViolationException("LEAVE_STARTED", "Leave that has started cannot be cancelled.");
        }
        this.status = LeaveStatus.CANCELLED;
    }

    /** Counts against the yearly entitlement. */
    public boolean counts() {
        return status == LeaveStatus.PENDING || status == LeaveStatus.APPROVED;
    }
}
