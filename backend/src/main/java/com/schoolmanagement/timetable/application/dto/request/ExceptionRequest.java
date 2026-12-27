package com.schoolmanagement.timetable.application.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/** The teacher of a lesson is absent on {@code date}; {@code replacementTeacherId} covers it (null = no cover). */
public record ExceptionRequest(@NotNull LocalDate date, @Size(max = 500) String reason, UUID replacementTeacherId) {
}
