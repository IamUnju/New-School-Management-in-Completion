package com.schoolmanagement.examinations.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Pure result rules.
 * <ul>
 *   <li>Every mark becomes a percentage: marks obtained ÷ maximum marks × 100 (not every assessment is out of 100).</li>
 *   <li>Subject result = Σ over assessment types (average % of that type × weight of the type for the student's
 *       level) ÷ Σ weights of the types that have marks. Inside a type, an assessment's own weight (default 1)
 *       weights the average. When no type present has a weight, the types count equally.</li>
 *   <li>Competency grading: the average of the grade points of the competency marks, then the nearest grade.</li>
 *   <li>Overall: average of the subject percentages, its grade, and the division from the best N subjects' points.</li>
 * </ul>
 */
public final class ResultCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private ResultCalculator() {
    }

    /**
     * One counted mark.
     *
     * @param assessmentWeight optional weight inside its assessment type (null = 1)
     * @param competencyGrade  competency grading only
     */
    public record Mark(UUID assessmentTypeId, BigDecimal marksObtained, BigDecimal maximumMarks, BigDecimal assessmentWeight,
                       String competencyGrade) {

        public static Mark percentage(UUID typeId, BigDecimal obtained, BigDecimal maximum) {
            return new Mark(typeId, obtained, maximum, null, null);
        }

        public static Mark competency(UUID typeId, String grade) {
            return new Mark(typeId, null, null, null, grade);
        }

        BigDecimal percent() {
            return marksObtained.multiply(HUNDRED).divide(maximumMarks, 6, RoundingMode.HALF_UP);
        }

        BigDecimal weight() {
            return assessmentWeight == null || assessmentWeight.signum() <= 0 ? BigDecimal.ONE : assessmentWeight;
        }
    }

    public record SubjectOutcome(BigDecimal percentage, String grade, BigDecimal points, String remarks, int assessments) {
    }

    public record OverallOutcome(BigDecimal average, String grade, BigDecimal totalPoints, String division, int subjects) {
    }

    /**
     * @param typeWeights weight of each assessment type for the student's education level (missing or zero = not counted,
     *                    unless no present type has a weight)
     * @return empty when no mark counts
     */
    public static Optional<SubjectOutcome> subject(GradingScheme scheme, Map<UUID, BigDecimal> typeWeights, List<Mark> marks) {
        if (scheme.competency()) {
            List<BigDecimal> points = marks.stream().map(m -> scheme.band(m.competencyGrade()))
                    .flatMap(Optional::stream).map(GradingScheme.Band::points).filter(Objects::nonNull).toList();
            if (points.isEmpty()) {
                return Optional.empty();
            }
            BigDecimal average = points.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(points.size()), 4, RoundingMode.HALF_UP);
            return scheme.competencyFor(average).map(b -> new SubjectOutcome(null, b.grade(), b.points(), b.remarks(), points.size()));
        }
        List<Mark> counted = marks.stream()
                .filter(m -> m.marksObtained() != null && m.maximumMarks() != null && m.maximumMarks().signum() > 0)
                .toList();
        if (counted.isEmpty()) {
            return Optional.empty();
        }
        Map<UUID, List<Mark>> byType = new LinkedHashMap<>();
        counted.forEach(m -> byType.computeIfAbsent(m.assessmentTypeId(), k -> new ArrayList<>()).add(m));
        boolean anyWeight = byType.keySet().stream().anyMatch(t -> positive(typeWeights.get(t)));
        BigDecimal weighted = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;
        for (Map.Entry<UUID, List<Mark>> entry : byType.entrySet()) {
            BigDecimal typeWeight = anyWeight ? typeWeights.get(entry.getKey()) : BigDecimal.ONE;
            if (!positive(typeWeight)) {
                continue;
            }
            BigDecimal sum = BigDecimal.ZERO;
            BigDecimal weights = BigDecimal.ZERO;
            for (Mark mark : entry.getValue()) {
                sum = sum.add(mark.percent().multiply(mark.weight()));
                weights = weights.add(mark.weight());
            }
            BigDecimal typeAverage = sum.divide(weights, 6, RoundingMode.HALF_UP);
            weighted = weighted.add(typeAverage.multiply(typeWeight));
            totalWeight = totalWeight.add(typeWeight);
        }
        BigDecimal percentage = weighted.divide(totalWeight, 2, RoundingMode.HALF_UP).min(HUNDRED);
        Optional<GradingScheme.Band> band = scheme.gradeFor(percentage);
        return Optional.of(new SubjectOutcome(percentage, band.map(GradingScheme.Band::grade).orElse(null),
                band.map(GradingScheme.Band::points).orElse(null), band.map(GradingScheme.Band::remarks).orElse(null),
                counted.size()));
    }

    /** Overall outcome of one student from their subject outcomes. */
    public static OverallOutcome overall(GradingScheme scheme, List<SubjectOutcome> subjects) {
        if (subjects.isEmpty()) {
            return new OverallOutcome(null, null, null, null, 0);
        }
        if (scheme.competency()) {
            List<BigDecimal> points = subjects.stream().map(SubjectOutcome::points).filter(Objects::nonNull).toList();
            String grade = points.isEmpty() ? null : scheme.competencyFor(points.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(points.size()), 4, RoundingMode.HALF_UP)).map(GradingScheme.Band::grade).orElse(null);
            return new OverallOutcome(null, grade, null, null, subjects.size());
        }
        List<BigDecimal> percentages = subjects.stream().map(SubjectOutcome::percentage).filter(Objects::nonNull).toList();
        BigDecimal average = percentages.isEmpty() ? null : percentages.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(percentages.size()), 2, RoundingMode.HALF_UP);
        String grade = scheme.gradeFor(average).map(GradingScheme.Band::grade).orElse(null);
        Optional<GradingScheme.DivisionResult> division = scheme.division(subjects.stream().map(SubjectOutcome::points).toList());
        return new OverallOutcome(average, grade, division.map(GradingScheme.DivisionResult::totalPoints).orElse(null),
                division.map(GradingScheme.DivisionResult::division).orElse(null), subjects.size());
    }

    private static boolean positive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }
}
