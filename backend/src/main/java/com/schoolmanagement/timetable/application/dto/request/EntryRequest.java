package com.schoolmanagement.timetable.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** A manual lesson (one period). */
public record EntryRequest(@NotNull UUID classId, @NotNull UUID subjectId, @NotNull UUID teacherId, UUID classroomId,
                           @NotNull @Min(1) @Max(7) Integer dayOfWeek, @NotNull UUID periodId) {
}
