package com.schoolmanagement.examinations.domain;

import com.schoolmanagement.examinations.domain.service.GradingScheme;
import com.schoolmanagement.examinations.domain.service.ResultCalculator;
import com.schoolmanagement.examinations.domain.service.ResultCalculator.Mark;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.schoolmanagement.examinations.domain.GradingSchemeTest.d;
import static com.schoolmanagement.examinations.domain.GradingSchemeTest.scheme;
import static org.assertj.core.api.Assertions.assertThat;

/** Subject results from weighted assessment types, and the overall result of a student. */
class ResultCalculatorTest {

    static final UUID TEST = UUID.randomUUID();
    static final UUID ASSIGNMENT = UUID.randomUUID();
    static final UUID TERMINAL = UUID.randomUUID();
    static final Map<UUID, BigDecimal> WEIGHTS = Map.of(TEST, d("20"), ASSIGNMENT, d("10"), TERMINAL, d("50"));

    @Test
    void marksAreConvertedToPercentagesWhateverTheMaximum() {
        GradingScheme o = scheme("O_LEVEL");
        // 18/20 = 90 %, 45/50 = 90 % → 90 % (one type only)
        var result = ResultCalculator.subject(o, WEIGHTS, List.of(Mark.percentage(TEST, d("18"), d("20")),
                Mark.percentage(TEST, d("45"), d("50")))).orElseThrow();
        assertThat(result.percentage()).isEqualByComparingTo("90.00");
        assertThat(result.grade()).isEqualTo("A");
        assertThat(result.points()).isEqualByComparingTo("1");
        assertThat(result.assessments()).isEqualTo(2);
    }

    @Test
    void typesAreWeightedForTheLevelAndMissingTypesDoNotCountAgainstTheStudent() {
        GradingScheme o = scheme("O_LEVEL");
        // test 90 % (weight 20), terminal 80 % (weight 50): (1800 + 4000) / 70 = 82.857 → 82.86
        var two = ResultCalculator.subject(o, WEIGHTS, List.of(Mark.percentage(TEST, d("45"), d("50")),
                Mark.percentage(TERMINAL, d("80"), d("100")))).orElseThrow();
        assertThat(two.percentage()).isEqualByComparingTo("82.86");
        // all three: assignment 50 % (10), test 90 % (20), terminal 80 % (50): (500 + 1800 + 4000) / 80 = 78.75
        var three = ResultCalculator.subject(o, WEIGHTS, List.of(Mark.percentage(ASSIGNMENT, d("5"), d("10")),
                Mark.percentage(TEST, d("45"), d("50")), Mark.percentage(TERMINAL, d("80"), d("100")))).orElseThrow();
        assertThat(three.percentage()).isEqualByComparingTo("78.75");
        assertThat(three.grade()).isEqualTo("A");
    }

    @Test
    void anAssessmentsOwnWeightCountsInsideItsType() {
        GradingScheme o = scheme("O_LEVEL");
        // two tests: 100 % with weight 3, 60 % with weight 1 → 90 %
        var result = ResultCalculator.subject(o, WEIGHTS, List.of(new Mark(TEST, d("10"), d("10"), d("3"), null),
                new Mark(TEST, d("6"), d("10"), d("1"), null))).orElseThrow();
        assertThat(result.percentage()).isEqualByComparingTo("90.00");
    }

    @Test
    void typesWithoutAnyWeightCountEqually() {
        GradingScheme primary = scheme("PRIMARY");
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        var result = ResultCalculator.subject(primary, Map.of(), List.of(Mark.percentage(a, d("40"), d("100")),
                Mark.percentage(b, d("80"), d("100")))).orElseThrow();
        assertThat(result.percentage()).isEqualByComparingTo("60.00");
        assertThat(result.grade()).isEqualTo("C");
        // a type with weight zero is left out when another type has a weight
        var zero = ResultCalculator.subject(primary, Map.of(a, BigDecimal.ZERO, b, d("50")),
                List.of(Mark.percentage(a, d("40"), d("100")), Mark.percentage(b, d("80"), d("100")))).orElseThrow();
        assertThat(zero.percentage()).isEqualByComparingTo("80.00");
        assertThat(ResultCalculator.subject(primary, WEIGHTS, List.of())).isEmpty();
    }

    @Test
    void competencyResultsAverageThePointsOfTheGrades() {
        GradingScheme baby = scheme("PRE_PRIMARY");
        var result = ResultCalculator.subject(baby, Map.of(), List.of(Mark.competency(TEST, "EXCELLENT"),
                Mark.competency(TEST, "GOOD"), Mark.competency(TEST, "good"))).orElseThrow();
        assertThat(result.grade()).isEqualTo("GOOD"); // (4 + 3 + 3) / 3 = 3.33
        assertThat(result.percentage()).isNull();
        var overall = ResultCalculator.overall(baby, List.of(result,
                ResultCalculator.subject(baby, Map.of(), List.of(Mark.competency(TEST, "EXCELLENT"))).orElseThrow()));
        assertThat(overall.grade()).isEqualTo("EXCELLENT"); // (3 + 4) / 2 = 3.5 → tie goes up
        assertThat(overall.average()).isNull();
        assertThat(overall.division()).isNull();
    }

    @Test
    void overallResultHasAverageGradeAndDivisionOfTheBestSeven() {
        GradingScheme o = scheme("O_LEVEL");
        List<ResultCalculator.SubjectOutcome> subjects = new ArrayList<>();
        for (String pct : List.of("80", "78", "70", "66", "50", "47", "35", "10")) {
            subjects.add(ResultCalculator.subject(o, WEIGHTS, List.of(Mark.percentage(TERMINAL, d(pct), d("100")))).orElseThrow());
        }
        var overall = ResultCalculator.overall(o, subjects);
        // average of eight subjects = 436 / 8 = 54.5 → C; best seven points: 1+1+2+2+3+3+4 = 16 → Division I
        assertThat(overall.average()).isEqualByComparingTo("54.50");
        assertThat(overall.grade()).isEqualTo("C");
        assertThat(overall.totalPoints()).isEqualByComparingTo("16");
        assertThat(overall.division()).isEqualTo("I");
        assertThat(overall.subjects()).isEqualTo(8);
        var few = ResultCalculator.overall(o, subjects.subList(0, 3));
        assertThat(few.division()).isNull();
        assertThat(few.totalPoints()).isNull();
    }
}
