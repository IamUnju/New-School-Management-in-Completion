package com.schoolmanagement.payroll.application.dto.request;

import com.schoolmanagement.payroll.domain.model.CalculationType;
import com.schoolmanagement.payroll.domain.model.ComponentType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Requests of the payroll screens. */
public final class PayrollRequests {

    private PayrollRequests() {
    }

    public record RateInput(@NotNull LocalDate effectiveFrom, LocalDate effectiveTo, @DecimalMin("0") BigDecimal lowerBound,
                            @DecimalMin("0") BigDecimal upperBound, @DecimalMin("0") BigDecimal fixedAmount,
                            @DecimalMin("0") @DecimalMax("100") BigDecimal ratePercent) {
    }

    public record ComponentRequest(@NotBlank @Pattern(regexp = "[A-Za-z0-9_]{2,30}") String code,
                                   @NotBlank @Size(max = 100) String name, @NotNull ComponentType type,
                                   @NotNull CalculationType calculation, boolean taxable, boolean statutory,
                                   @Min(0) @Max(999) int sortOrder, boolean active,
                                   @NotNull @Size(max = 30) List<@Valid RateInput> rates) {
    }

    public record StructureItem(@NotNull UUID componentId, @DecimalMin("0") BigDecimal defaultAmount) {
    }

    public record StructureRequest(@NotBlank @Size(max = 150) String name, @Size(max = 255) String description, boolean active,
                                   @NotNull @Size(max = 40) List<@Valid StructureItem> components) {
    }

    public record AssignmentRequest(@NotNull UUID structureId, @NotNull @DecimalMin("0") BigDecimal basicSalary,
                                    @NotNull LocalDate effectiveFrom) {
    }

    public record EmployeeComponentRequest(@NotNull UUID componentId, @DecimalMin("0") BigDecimal amount,
                                           @NotNull LocalDate effectiveFrom, LocalDate effectiveTo, @Size(max = 255) String note) {
    }

    public record EndRequest(@NotNull LocalDate endDate) {
    }

    public record PeriodRequest(@Min(2000) @Max(2100) int year, @Min(1) @Max(12) int month, @Min(1) @Max(31) Integer workingDays) {
    }

    public record WorkingDaysRequest(@Min(1) @Max(31) int workingDays) {
    }

    public record PayRequest(@NotNull LocalDate paymentDate, @Size(max = 100) String reference) {
    }

    public record CancelRequest(@Size(max = 500) String reason) {
    }
}
