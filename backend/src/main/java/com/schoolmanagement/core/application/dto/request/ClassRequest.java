package com.schoolmanagement.core.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** academicYearId, gradeLevelId and streamId are fixed after creation; name, capacity and teacher can change. */
public record ClassRequest(@NotNull UUID academicYearId,
                           @NotNull UUID gradeLevelId,
                           UUID streamId,
                           @Size(max = 100) String name,
                           @Min(1) @Max(500) Integer capacity,
                           UUID classTeacherId) {
}
