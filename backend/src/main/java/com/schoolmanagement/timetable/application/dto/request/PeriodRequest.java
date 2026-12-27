package com.schoolmanagement.timetable.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;
import java.util.UUID;

/** {@code levelId} null = the school-wide day plan (ignored on update). */
public record PeriodRequest(UUID levelId, @NotBlank @Size(max = 50) String name, @NotNull @Min(1) @Max(30) Integer sequenceNumber,
                            @NotNull LocalTime startTime, @NotNull LocalTime endTime, boolean breakPeriod) {
}
