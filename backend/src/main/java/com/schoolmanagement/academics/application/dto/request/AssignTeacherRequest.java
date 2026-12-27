package com.schoolmanagement.academics.application.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** {@code termId} null = the whole academic year. Replaces the current teacher of that class subject and term. */
public record AssignTeacherRequest(@NotNull UUID classSubjectId, @NotNull UUID employeeId, UUID termId) {
}
