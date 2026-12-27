package com.schoolmanagement.timetable.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Move a lesson; {@code teacherId} null keeps the teacher. */
public record MoveEntryRequest(@NotNull @Min(1) @Max(7) Integer dayOfWeek, @NotNull UUID periodId, UUID classroomId,
                               UUID teacherId) {
}
