package com.schoolmanagement.students.application.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/** Move to another class of the same academic year. */
public record TransferRequest(@NotNull UUID toClassId, LocalDate transferDate, @Size(max = 1000) String reason) {
}
