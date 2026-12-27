package com.schoolmanagement.core.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record TermRequest(@Size(max = 50) String name,
                          @Min(1) @Max(6) int termNumber,
                          @NotNull LocalDate startDate,
                          @NotNull LocalDate endDate) {
}
