package com.schoolmanagement.core.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record AcademicYearRequest(@NotBlank @Size(max = 30) String name,
                                  @NotNull LocalDate startDate,
                                  @NotNull LocalDate endDate) {
}
