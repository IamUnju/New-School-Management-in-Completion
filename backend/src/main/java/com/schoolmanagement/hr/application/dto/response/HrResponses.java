package com.schoolmanagement.hr.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Responses of the HR screens. */
public final class HrResponses {

    private HrResponses() {
    }

    public record ContractResponse(UUID id, String type, LocalDate startDate, LocalDate endDate, BigDecimal basicSalary,
                                   String status, String notes, boolean expiresSoon) {
    }

    public record QualificationResponse(UUID id, String name, String level, String institution, Integer completionYear) {
    }

    public record DocumentResponse(UUID id, String type, String fileName, OffsetDateTime uploadedAt) {
    }

    /** {@code onLeave}: the employee has approved leave on that day (pre-filled as ON_LEAVE when unrecorded). */
    public record AttendanceRow(UUID employeeId, String employeeNumber, String employeeName, String departmentName,
                                String status, LocalTime checkIn, LocalTime checkOut, String remarks, boolean onLeave,
                                boolean recorded) {
    }

    public record AttendanceRegister(LocalDate date, boolean workingDay, List<AttendanceRow> rows, Map<String, Long> counts) {
    }

    public record AttendanceSummaryRow(UUID employeeId, String employeeNumber, String employeeName, int present, int late,
                                       int absent, int onLeave, int unrecorded) {
    }

    public record AttendanceSummary(LocalDate from, LocalDate to, int workingDays, List<AttendanceSummaryRow> rows) {
    }

    public record LeaveTypeResponse(UUID id, String name, int annualDays, boolean paid, boolean active) {
    }

    public record LeaveRequestResponse(UUID id, UUID employeeId, String employeeNumber, String employeeName,
                                       UUID leaveTypeId, String leaveTypeName, boolean paid, LocalDate startDate,
                                       LocalDate endDate, int days, String reason, String status,
                                       OffsetDateTime requestedAt, OffsetDateTime decidedAt, String decisionNote,
                                       boolean ownRequest) {
    }

    /** Per leave type for one calendar year: entitlement, approved days, pending days, what is left. */
    public record LeaveBalance(UUID leaveTypeId, String leaveTypeName, boolean paid, int entitlement, int taken,
                               int pending, int remaining) {
    }

    public record ExpiringContract(UUID employeeId, String employeeNumber, String employeeName, String type,
                                   LocalDate endDate) {
    }

    public record MyLeave(UUID employeeId, String employeeName, int year, List<LeaveBalance> balances,
                          List<LeaveRequestResponse> requests) {
    }
}
