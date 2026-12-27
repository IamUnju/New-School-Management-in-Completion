package com.schoolmanagement.examinations.domain;

import com.schoolmanagement.examinations.domain.model.GradingSystem;
import com.schoolmanagement.examinations.domain.model.GradingType;
import com.schoolmanagement.examinations.domain.service.DefaultGrading;
import com.schoolmanagement.examinations.domain.service.GradingScheme;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Grade bands, points, divisions over the best N subjects: all read from data. */
class GradingSchemeTest {

    static GradingScheme scheme(String levelCode) {
        DefaultGrading.SystemDefinition d = DefaultGrading.SYSTEMS.stream().filter(s -> s.levelCode().equals(levelCode))
                .findFirst().orElseThrow();
        GradingSystem system = new GradingSystem(UUID.randomUUID(), d.name(), d.type());
        system.configure(d.name(), d.bestN(), d.positions());
        system.replaceScales(d.scales(), d.divisions());
        return system.scheme();
    }

    static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    @Test
    void percentagesFallInTheirBandIncludingTheBoundaries() {
        GradingScheme o = scheme("O_LEVEL");
        assertThat(o.gradeFor(d("75")).orElseThrow().grade()).isEqualTo("A");
        assertThat(o.gradeFor(d("74.99")).orElseThrow().grade()).isEqualTo("B");
        assertThat(o.gradeFor(d("74.995")).orElseThrow().grade()).isEqualTo("A"); // rounds to 75.00
        assertThat(o.gradeFor(d("74.994")).orElseThrow().grade()).isEqualTo("B");
        assertThat(o.gradeFor(d("0")).orElseThrow().grade()).isEqualTo("F");
        assertThat(o.gradeFor(d("100")).orElseThrow().points()).isEqualByComparingTo("1");
        assertThat(o.gradeFor(d("44.5")).orElseThrow().grade()).isEqualTo("D");
        GradingScheme primary = scheme("PRIMARY");
        assertThat(primary.gradeFor(d("81")).orElseThrow().grade()).isEqualTo("A");
        assertThat(primary.gradeFor(d("20.99")).orElseThrow().grade()).isEqualTo("E");
        assertThat(primary.gradeFor(d("55")).orElseThrow().points()).isNull();
    }

    @Test
    void whetherFewerPointsIsBetterComesFromTheData() {
        assertThat(scheme("O_LEVEL").lowerPointsBetter()).isTrue();
        assertThat(scheme("A_LEVEL").lowerPointsBetter()).isTrue();
        GradingScheme reversed = new GradingScheme(GradingType.PERCENTAGE, List.of(
                new GradingScheme.Band(d("50"), d("100"), "PASS", d("2"), null),
                new GradingScheme.Band(d("0"), d("49.99"), "FAIL", d("0"), null)), List.of(), 2, true);
        assertThat(reversed.lowerPointsBetter()).isFalse();
        assertThat(reversed.division(List.of(d("2"), d("0"), d("2"))).orElseThrow().totalPoints()).isEqualByComparingTo("4");
    }

    @Test
    void oLevelDivisionUsesTheBestSevenSubjects() {
        GradingScheme o = scheme("O_LEVEL");
        // eight subjects: the worst (F = 5) is dropped → 1+1+2+2+3+3+4 = 16 → Division I
        var result = o.division(List.of(d("1"), d("5"), d("1"), d("2"), d("2"), d("3"), d("3"), d("4"))).orElseThrow();
        assertThat(result.totalPoints()).isEqualByComparingTo("16");
        assertThat(result.division()).isEqualTo("I");
        assertThat(o.division(List.of(d("2"), d("3"), d("3"), d("3"), d("3"), d("3"), d("3"))).orElseThrow().division()).isEqualTo("II"); // 20
        assertThat(o.division(List.of(d("5"), d("5"), d("5"), d("5"), d("5"), d("4"), d("5"))).orElseThrow().division()).isEqualTo("0");
        // fewer subjects than N: the division cannot be decided
        assertThat(o.division(List.of(d("1"), d("1")))).isEmpty();
        // primary has no divisions at all
        assertThat(scheme("PRIMARY").division(List.of(d("1"), d("1"), d("1"), d("1"), d("1"), d("1"), d("1")))).isEmpty();
    }

    @Test
    void aLevelDivisionUsesTheBestThreeSubjects() {
        GradingScheme a = scheme("A_LEVEL");
        var result = a.division(List.of(d("2"), d("1"), d("7"), d("3"))).orElseThrow();
        assertThat(result.totalPoints()).isEqualByComparingTo("6");
        assertThat(result.division()).isEqualTo("I");
        assertThat(a.division(List.of(d("4"), d("4"), d("4"))).orElseThrow().division()).isEqualTo("II");
        assertThat(a.division(List.of(d("7"), d("7"), d("6"))).orElseThrow().division()).isEqualTo("0");
    }

    @Test
    void competencyGradesAreMatchedByNameAndAveragedByPoints() {
        GradingScheme c = scheme("PRE_PRIMARY");
        assertThat(c.competency()).isTrue();
        assertThat(c.band("excellent").orElseThrow().points()).isEqualByComparingTo("4");
        assertThat(c.band("FAST")).isEmpty();
        assertThat(c.competencyFor(d("3.4")).orElseThrow().grade()).isEqualTo("GOOD");
        assertThat(c.competencyFor(d("3.5")).orElseThrow().grade()).isEqualTo("EXCELLENT"); // a tie goes to the better grade
        assertThat(c.gradeFor(d("90"))).isEmpty();
    }

    @Test
    void invalidScalesAreRejectedAsAWhole() {
        GradingSystem system = new GradingSystem(UUID.randomUUID(), "Test", GradingType.PERCENTAGE);
        assertThatThrownBy(() -> system.replaceScales(List.of(
                new GradingSystem.ScaleSpec(d("50"), d("100"), "A", d("1"), null),
                new GradingSystem.ScaleSpec(d("0"), d("50"), "B", d("2"), null)), List.of()))
                .isInstanceOf(BusinessRuleViolationException.class).hasMessageContaining("overlap");
        assertThatThrownBy(() -> system.replaceScales(List.of(
                new GradingSystem.ScaleSpec(d("60"), d("100"), "A", d("1"), null),
                new GradingSystem.ScaleSpec(d("0"), d("49.99"), "B", d("2"), null)), List.of()))
                .hasMessageContaining("gap");
        assertThatThrownBy(() -> system.replaceScales(List.of(
                new GradingSystem.ScaleSpec(d("10"), d("100"), "A", d("1"), null)), List.of()))
                .hasMessageContaining("0 to 100");
        assertThatThrownBy(() -> system.replaceScales(List.of(
                new GradingSystem.ScaleSpec(d("50"), d("100"), "A", d("1"), null),
                new GradingSystem.ScaleSpec(d("0"), d("49.99"), "a", d("2"), null)), List.of()))
                .hasMessageContaining("twice");
        // divisions need best N and must not overlap
        assertThatThrownBy(() -> system.replaceScales(List.of(
                new GradingSystem.ScaleSpec(d("0"), d("100"), "A", d("1"), null)),
                List.of(new GradingSystem.DivisionSpec("I", d("1"), d("5")))))
                .hasMessageContaining("best subjects");
        system.configure("Test", 2, true);
        assertThatThrownBy(() -> system.replaceScales(List.of(
                new GradingSystem.ScaleSpec(d("0"), d("100"), "A", d("1"), null)),
                List.of(new GradingSystem.DivisionSpec("I", d("1"), d("5")), new GradingSystem.DivisionSpec("II", d("5"), d("9")))))
                .hasMessageContaining("overlap");
        // competency systems have no ranking
        GradingSystem competency = new GradingSystem(UUID.randomUUID(), "Baby", GradingType.COMPETENCY);
        assertThatThrownBy(() -> competency.configure("Baby", 3, false)).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> competency.replaceScales(List.of(
                new GradingSystem.ScaleSpec(d("0"), d("100"), "GOOD", d("1"), null)), List.of()))
                .hasMessageContaining("no percentage range");
    }
}
