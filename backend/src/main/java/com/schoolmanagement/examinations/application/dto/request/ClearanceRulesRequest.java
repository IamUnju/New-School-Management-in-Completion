package com.schoolmanagement.examinations.application.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** All rules of an examination. A rule without grade level is the general rule. */
public record ClearanceRulesRequest(@NotNull @Size(max = 30) List<@Valid Rule> rules) {

    public record Rule(UUID gradeLevelId,
                       @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal minimumPercentPaid,
                       Boolean includeArrears) {
        public boolean arrears() {
            return includeArrears == null || includeArrears;
        }
    }
}
