package com.schoolmanagement.finance.application.dto.request;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record AwardScholarshipRequest(@NotNull UUID scholarshipId, @NotNull LocalDate effectiveFrom, LocalDate effectiveTo) {
}
