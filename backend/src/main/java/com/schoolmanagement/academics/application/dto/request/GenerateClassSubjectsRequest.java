package com.schoolmanagement.academics.application.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/** Adds the curriculum's compulsory subjects (and A-Level combination subjects) to every class of the year. */
public record GenerateClassSubjectsRequest(@NotNull UUID academicYearId, List<UUID> classIds) {
}
