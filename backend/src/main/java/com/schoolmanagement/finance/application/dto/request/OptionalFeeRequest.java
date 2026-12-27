package com.schoolmanagement.finance.application.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record OptionalFeeRequest(@NotNull UUID categoryId, @NotNull UUID academicYearId) {
}
