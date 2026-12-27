package com.schoolmanagement.examinations.domain.service;

import com.schoolmanagement.examinations.domain.model.GradingType;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The grading rules of one education level as a pure value object: grade bands (percentage ranges or competency
 * grades), points, division bands over the best N subjects, and whether positions are given.
 *
 * <p>Whether fewer points is better (NECTA: A = 1) or more points is better is read from the data: it compares the
 * points of the highest band with those of the lowest band.
 */
public record GradingScheme(GradingType type, List<Band> bands, List<DivisionBand> divisions, Integer bestN,
                            boolean usesPositions) {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    /** Largest allowed gap between two neighbouring bands (e.g. 74.99 → 75). */
    private static final BigDecimal MAX_GAP = new BigDecimal("0.01");

    public GradingScheme {
        bands = List.copyOf(bands);
        divisions = List.copyOf(divisions);
    }

    public record Band(BigDecimal min, BigDecimal max, String grade, BigDecimal points, String remarks) {
    }

    public record DivisionBand(String division, BigDecimal minPoints, BigDecimal maxPoints) {
        boolean contains(BigDecimal total) {
            return total.compareTo(minPoints) >= 0 && total.compareTo(maxPoints) <= 0;
        }
    }

    /** Total points of the best N subjects and the division they fall in (null when no band matches). */
    public record DivisionResult(BigDecimal totalPoints, String division) {
    }

    public boolean competency() {
        return type == GradingType.COMPETENCY;
    }

    /** Checks the bands and divisions as a whole; throws a {@link BusinessRuleViolationException} with a clear message. */
    public void validate() {
        if (bands.isEmpty()) {
            throw invalid("NO_GRADES", "Add at least one grade.");
        }
        Set<String> grades = new HashSet<>();
        for (Band band : bands) {
            if (band.grade() == null || band.grade().isBlank() || band.grade().length() > 50) {
                throw invalid("GRADE_REQUIRED", "Every band needs a grade (max 50 characters).");
            }
            if (!grades.add(band.grade().toUpperCase())) {
                throw invalid("DUPLICATE_GRADE", "Grade " + band.grade() + " appears twice.");
            }
            if (band.remarks() != null && band.remarks().length() > 100) {
                throw invalid("REMARK_TOO_LONG", "A remark can have at most 100 characters.");
            }
        }
        if (competency()) {
            for (Band band : bands) {
                if (band.min() != null || band.max() != null) {
                    throw invalid("COMPETENCY_NO_RANGE", "Competency grades have no percentage range.");
                }
                if (band.points() == null) {
                    throw invalid("POINTS_REQUIRED", "Competency grades need points to order them (e.g. 4 = excellent).");
                }
            }
            if (!divisions.isEmpty()) {
                throw invalid("COMPETENCY_NO_RANKING", "Competency grading has no divisions.");
            }
            return;
        }
        List<Band> ascending = new ArrayList<>(bands);
        for (Band band : ascending) {
            if (band.min() == null || band.max() == null) {
                throw invalid("RANGE_REQUIRED", "Grade " + band.grade() + " needs a minimum and maximum percentage.");
            }
            if (band.min().compareTo(ZERO) < 0 || band.max().compareTo(HUNDRED) > 0 || band.min().compareTo(band.max()) > 0) {
                throw invalid("INVALID_RANGE", "Grade " + band.grade() + ": the range must lie within 0–100 and minimum ≤ maximum.");
            }
        }
        ascending.sort(Comparator.comparing(Band::min));
        if (ascending.getFirst().min().compareTo(ZERO) != 0 || ascending.getLast().max().compareTo(HUNDRED) != 0) {
            throw invalid("RANGE_NOT_COVERED", "The grades must cover every percentage from 0 to 100.");
        }
        for (int i = 1; i < ascending.size(); i++) {
            Band previous = ascending.get(i - 1);
            Band current = ascending.get(i);
            if (current.min().compareTo(previous.max()) <= 0) {
                throw invalid("OVERLAPPING_GRADES", "Grades " + previous.grade() + " and " + current.grade() + " overlap.");
            }
            if (current.min().subtract(previous.max()).compareTo(MAX_GAP) > 0) {
                throw invalid("RANGE_NOT_COVERED", "There is a gap between grades " + previous.grade() + " and " + current.grade() + ".");
            }
        }
        boolean needsPoints = bestN != null || !divisions.isEmpty();
        if (needsPoints && bands.stream().anyMatch(b -> b.points() == null)) {
            throw invalid("POINTS_REQUIRED", "Every grade needs points when divisions are used.");
        }
        if (!divisions.isEmpty() && bestN == null) {
            throw invalid("BEST_N_REQUIRED", "Set the number of best subjects that count for the division.");
        }
        Set<String> names = new HashSet<>();
        List<DivisionBand> sorted = new ArrayList<>(divisions);
        for (DivisionBand d : sorted) {
            if (d.division() == null || d.division().isBlank() || d.division().length() > 10) {
                throw invalid("DIVISION_REQUIRED", "Every division needs a name (max 10 characters).");
            }
            if (!names.add(d.division().toUpperCase())) {
                throw invalid("DUPLICATE_DIVISION", "Division " + d.division() + " appears twice.");
            }
            if (d.minPoints() == null || d.maxPoints() == null || d.minPoints().compareTo(d.maxPoints()) > 0) {
                throw invalid("INVALID_RANGE", "Division " + d.division() + ": minimum points must not exceed maximum points.");
            }
        }
        sorted.sort(Comparator.comparing(DivisionBand::minPoints));
        for (int i = 1; i < sorted.size(); i++) {
            if (sorted.get(i).minPoints().compareTo(sorted.get(i - 1).maxPoints()) <= 0) {
                throw invalid("OVERLAPPING_DIVISIONS", "Divisions " + sorted.get(i - 1).division() + " and "
                        + sorted.get(i).division() + " overlap.");
            }
        }
    }

    /** The band of a percentage: the band with the highest minimum not above it (bands may be 74.99 / 75). */
    public Optional<Band> gradeFor(BigDecimal percentage) {
        if (percentage == null || competency()) {
            return Optional.empty();
        }
        BigDecimal value = percentage.setScale(2, RoundingMode.HALF_UP);
        return bands.stream().filter(b -> b.min() != null && b.min().compareTo(value) <= 0)
                .max(Comparator.comparing(Band::min));
    }

    /** A competency grade by name (case-insensitive). */
    public Optional<Band> band(String grade) {
        if (grade == null) {
            return Optional.empty();
        }
        return bands.stream().filter(b -> b.grade().equalsIgnoreCase(grade.trim())).findFirst();
    }

    /** The competency grade nearest to an average of points; a tie goes to the better grade. */
    public Optional<Band> competencyFor(BigDecimal averagePoints) {
        if (averagePoints == null) {
            return Optional.empty();
        }
        boolean lowerBetter = lowerPointsBetter();
        return bands.stream().filter(b -> b.points() != null).min(Comparator
                .comparing((Band b) -> b.points().subtract(averagePoints).abs())
                .thenComparing(Band::points, lowerBetter ? Comparator.naturalOrder() : Comparator.reverseOrder()));
    }

    /** True when the best band has fewer points than the worst band (NECTA style: A = 1). */
    public boolean lowerPointsBetter() {
        List<Band> withPoints = bands.stream().filter(b -> b.points() != null).toList();
        if (withPoints.size() < 2) {
            return false;
        }
        if (competency()) {
            // competency grades are ordered by points alone; more points means better unless data says otherwise
            return false;
        }
        Band best = withPoints.stream().filter(b -> b.min() != null).max(Comparator.comparing(Band::min)).orElseThrow();
        Band worst = withPoints.stream().filter(b -> b.min() != null).min(Comparator.comparing(Band::min)).orElseThrow();
        return best.points().compareTo(worst.points()) < 0;
    }

    /**
     * Total points of the best N subjects and the division. Empty when the scheme has no best N, or when the student
     * has fewer subjects with points than N (the division cannot be decided yet).
     */
    public Optional<DivisionResult> division(List<BigDecimal> subjectPoints) {
        if (bestN == null) {
            return Optional.empty();
        }
        List<BigDecimal> points = subjectPoints.stream().filter(Objects::nonNull).sorted().toList();
        if (points.size() < bestN) {
            return Optional.empty();
        }
        List<BigDecimal> best = lowerPointsBetter() ? points.subList(0, bestN)
                : points.reversed().subList(0, bestN);
        BigDecimal total = best.stream().reduce(BigDecimal.ZERO, BigDecimal::add).setScale(1, RoundingMode.HALF_UP);
        String division = divisions.stream().filter(d -> d.contains(total)).map(DivisionBand::division).findFirst().orElse(null);
        return Optional.of(new DivisionResult(total, division));
    }

    private static BusinessRuleViolationException invalid(String code, String message) {
        return new BusinessRuleViolationException(code, message);
    }
}
