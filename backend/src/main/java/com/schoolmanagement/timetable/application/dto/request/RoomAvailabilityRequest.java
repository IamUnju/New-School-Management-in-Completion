package com.schoolmanagement.timetable.application.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** Replaces the times a classroom cannot be used. */
public record RoomAvailabilityRequest(@NotNull @Size(max = 200) List<@Valid Slot> unavailable) {

    public record Slot(@NotNull @Min(1) @Max(7) Integer dayOfWeek, @NotNull UUID periodId) {
    }
}
