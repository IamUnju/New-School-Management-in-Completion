package com.schoolmanagement.finance.application.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Copies the fee structures of one year into drafts for another (terms matched by term number). */
public record CopyFeeStructuresRequest(@NotNull UUID fromAcademicYearId, @NotNull UUID toAcademicYearId) {
}
