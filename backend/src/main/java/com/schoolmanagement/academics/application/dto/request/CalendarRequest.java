package com.schoolmanagement.academics.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CalendarRequest(@NotNull UUID academicYearId, @NotBlank @Size(max = 150) String name) {
}
