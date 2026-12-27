package com.schoolmanagement.hr.application.dto.request;

import com.schoolmanagement.hr.domain.model.ContractType;
import com.schoolmanagement.hr.domain.model.StaffAttendanceStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Requests of the HR screens (contracts, qualifications, attendance, leave). */
public final class HrRequests {

    private HrRequests() {
    }

    public record ContractRequest(@NotNull ContractType type, @NotNull LocalDate startDate, LocalDate endDate,
                                  @NotNull @DecimalMin("0") BigDecimal basicSalary, @Size(max = 1000) String notes) {
    }

    public record EndContractRequest(LocalDate endDate, boolean terminated) {
    }

    public record QualificationRequest(@NotBlank @Size(max = 150) String name, @Size(max = 50) String level,
                                       @Size(max = 150) String institution, @Min(1950) @Max(2100) Integer completionYear) {
    }

    public record AttendanceEntry(@NotNull UUID employeeId, @NotNull StaffAttendanceStatus status, LocalTime checkIn,
                                  LocalTime checkOut, @Size(max = 255) String remarks) {
    }

    public record AttendanceRequest(@NotNull LocalDate date, @NotNull @Size(min = 1, max = 1000) List<@Valid AttendanceEntry> entries) {
    }

    public record LeaveTypeRequest(@NotBlank @Size(max = 100) String name, @Min(0) @Max(366) int annualDays, boolean paid,
                                   boolean active) {
    }

    /** {@code employeeId} empty = the signed-in employee. */
    public record LeaveInput(UUID employeeId, @NotNull UUID leaveTypeId, @NotNull LocalDate startDate,
                             @NotNull LocalDate endDate, @Size(max = 1000) String reason) {
    }

    public record DecisionRequest(@Size(max = 1000) String note) {
    }
}
