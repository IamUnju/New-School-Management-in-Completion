package com.schoolmanagement.examinations.application.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Requests of the grading set-up screens. */
public final class GradingRequests {

    private GradingRequests() {
    }

    public record GradeBand(@DecimalMin("0") @DecimalMax("100") BigDecimal minimumPercentage,
                            @DecimalMin("0") @DecimalMax("100") BigDecimal maximumPercentage,
                            @NotBlank @Size(max = 50) String grade,
                            @DecimalMin("0") @DecimalMax("999") BigDecimal points,
                            @Size(max = 100) String remarks) {
    }

    public record DivisionBand(@NotBlank @Size(max = 10) String division,
                               @NotNull @DecimalMin("0") BigDecimal minimumPoints,
                               @NotNull @DecimalMin("0") BigDecimal maximumPoints) {
    }

    public record GradingSystemRequest(@NotBlank @Size(max = 150) String name,
                                       @Min(1) @Max(20) Integer bestNSubjects,
                                       boolean usesPositions,
                                       @NotNull @Size(min = 1, max = 30) List<@Valid GradeBand> grades,
                                       @NotNull @Size(max = 20) List<@Valid DivisionBand> divisions) {
    }

    public record LevelWeight(@NotNull UUID levelId, @DecimalMin("0") @DecimalMax("100") BigDecimal weight) {
    }

    public record AssessmentTypeRequest(@NotBlank @Pattern(regexp = "[A-Za-z0-9_]{2,30}") String code,
                                        @NotBlank @Size(max = 100) String name,
                                        @DecimalMin("0") @DecimalMax("100") BigDecimal defaultWeight,
                                        boolean mainExamination,
                                        @NotNull @Size(max = 10) List<@Valid LevelWeight> levelWeights) {
    }
}
