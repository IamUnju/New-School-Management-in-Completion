package com.schoolmanagement.examinations.application.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Issue an examination number by Head Teacher override. */
public record OverrideRequest(@NotNull UUID studentId, @NotBlank @Size(min = 5, max = 1000) String reason) {
}
