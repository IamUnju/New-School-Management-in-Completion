package com.schoolmanagement.finance.application.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A fee structure for one grade level and year; {@code termId} empty on an item = charged once a year. */
public record FeeStructureRequest(@NotNull UUID academicYearId, @NotNull UUID gradeLevelId,
                                  @NotBlank @Size(max = 150) String name, @NotNull LocalDate effectiveFrom,
                                  LocalDate effectiveTo, @NotNull @Size(max = 100) List<@Valid Item> items) {

    public record Item(@NotNull UUID categoryId, UUID termId,
                       @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                       LocalDate dueDate) {
    }
}
