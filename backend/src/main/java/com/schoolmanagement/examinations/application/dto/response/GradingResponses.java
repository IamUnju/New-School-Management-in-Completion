package com.schoolmanagement.examinations.application.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Responses of the grading set-up screens. */
public final class GradingResponses {

    private GradingResponses() {
    }

    public record Grade(BigDecimal minimumPercentage, BigDecimal maximumPercentage, String grade, BigDecimal points,
                        String remarks) {
    }

    public record Division(String division, BigDecimal minimumPoints, BigDecimal maximumPoints) {
    }

    public record GradingSystemResponse(UUID id, UUID levelId, String levelCode, String levelName, String name,
                                        String gradingType, Integer bestNSubjects, boolean usesPositions,
                                        boolean lowerPointsBetter, List<Grade> grades, List<Division> divisions) {
    }

    /** {@code effectiveWeight}: the level's own weight, else the default weight. */
    public record LevelWeight(UUID levelId, String levelName, BigDecimal weight, BigDecimal effectiveWeight) {
    }

    public record AssessmentTypeResponse(UUID id, String code, String name, BigDecimal defaultWeight, boolean mainExamination,
                                         List<LevelWeight> levelWeights) {
    }

    public record SetupResponse(int gradingSystemsCreated, int assessmentTypesCreated) {
    }
}
