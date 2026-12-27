package com.schoolmanagement.academics.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Add a subject to a class ({@code classId}, {@code subjectId} are ignored on update). */
public record ClassSubjectRequest(UUID classId, UUID subjectId, @NotNull @Min(1) @Max(20) Integer periodsPerWeek,
                                  @Min(0) @Max(10) Integer doublePeriods, @Size(max = 30) String requiresRoomType,
                                  Boolean active) {
}
