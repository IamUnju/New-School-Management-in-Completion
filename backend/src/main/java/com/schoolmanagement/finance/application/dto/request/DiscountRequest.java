package com.schoolmanagement.finance.application.dto.request;

import com.schoolmanagement.finance.domain.model.DiscountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/** categoryId empty = whole invoice; academicYearId empty = every year. */
public record DiscountRequest(UUID categoryId, UUID academicYearId, @NotNull DiscountType type,
                              @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal value,
                              @NotBlank @Size(max = 500) String reason) {
}
