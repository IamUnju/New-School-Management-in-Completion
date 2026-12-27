package com.schoolmanagement.examinations.application.dto.request;

import com.schoolmanagement.examinations.domain.model.ExaminationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record ExaminationRequest(@NotNull UUID termId, @NotBlank @Size(max = 150) String name,
                                 @NotNull ExaminationType type, LocalDate startDate, LocalDate endDate) {
}
