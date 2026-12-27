package com.schoolmanagement.timetable.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** {@code timeLimitSeconds}: how long the solver may search (default from configuration). */
public record GenerateTimetableRequest(@NotNull UUID academicYearId, UUID termId, @NotBlank @Size(max = 100) String name,
                                       @Min(5) @Max(600) Integer timeLimitSeconds) {
}
