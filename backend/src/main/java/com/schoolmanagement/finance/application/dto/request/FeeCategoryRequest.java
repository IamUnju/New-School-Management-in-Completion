package com.schoolmanagement.finance.application.dto.request;

import com.schoolmanagement.finance.domain.model.AppliesTo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FeeCategoryRequest(@NotBlank @Size(max = 100) String name, @NotBlank @Size(max = 30) String code,
                                 AppliesTo appliesTo) {
}
