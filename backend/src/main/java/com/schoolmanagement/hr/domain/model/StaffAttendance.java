package com.schoolmanagement.hr.domain.model;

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
import java.time.LocalTime;
import java.util.UUID;

/** One employee's attendance on one day (one row per employee and date). */
@Entity
@Table(schema = "hr", name = "employee_attendance")
@AttributeOverride(name = "id", column = @Column(name = "attendance_id"))
@Getter
public class StaffAttendance extends TenantOwnedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Column(name = "attendance_date", nullable = false, updatable = false)
    private LocalDate date;

    @Column(name = "check_in")
    private LocalTime checkIn;

    @Column(name = "check_out")
    private LocalTime checkOut;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private StaffAttendanceStatus status;

    @Column(name = "remarks")
    private String remarks;

    @Column(name = "recorded_by")
    private UUID recordedBy;

    protected StaffAttendance() {
    }

    public StaffAttendance(UUID employeeId, LocalDate date) {
        this.employeeId = employeeId;
        this.date = date;
    }

    public void mark(StaffAttendanceStatus newStatus, LocalTime in, LocalTime out, String newRemarks, UUID by) {
        if (newStatus == null) {
            throw new BusinessRuleViolationException("STATUS_REQUIRED", "Choose present, absent, late or on leave.");
        }
        boolean away = newStatus == StaffAttendanceStatus.ABSENT || newStatus == StaffAttendanceStatus.ON_LEAVE;
        if (away && (in != null || out != null)) {
            throw new BusinessRuleViolationException("NO_TIMES_WHEN_AWAY", "An absent employee has no check-in or check-out time.");
        }
        if (in != null && out != null && !out.isAfter(in)) {
            throw new BusinessRuleViolationException("INVALID_TIME", "Check-out must be after check-in.");
        }
        this.status = newStatus;
        this.checkIn = in;
        this.checkOut = out;
        this.remarks = newRemarks == null || newRemarks.isBlank() ? null : newRemarks.trim();
        this.recordedBy = by;
    }
}
