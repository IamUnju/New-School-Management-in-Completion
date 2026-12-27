package com.schoolmanagement.finance.application.dto.request;

import com.schoolmanagement.finance.domain.model.ScholarshipType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ScholarshipRequest(@NotBlank @Size(max = 150) String name, @NotNull ScholarshipType type,
                                 @Digits(integer = 12, fraction = 2) BigDecimal value,
                                 @Size(max = 150) String sponsorName) {
}
