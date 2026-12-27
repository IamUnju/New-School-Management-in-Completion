package com.schoolmanagement.core.application.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GradeLevelRequest(@NotBlank @Size(max = 100) String name,
                                @NotBlank @Size(max = 30) String code,
                                @Min(1) @Max(999) int sequenceNumber) {
}
