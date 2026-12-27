package com.schoolmanagement.examinations.domain.service;

import com.schoolmanagement.examinations.domain.model.GradingSystem;
import com.schoolmanagement.examinations.domain.model.GradingType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Starting values for a new school (schools edit them afterwards): Tanzanian grading per education level and the
 * default assessment types with their weights. Used only when a school is set up, never at computation time.
 */
public final class DefaultGrading {

    private DefaultGrading() {
    }

    public record SystemDefinition(String levelCode, String name, GradingType type, Integer bestN, boolean positions,
                                   List<GradingSystem.ScaleSpec> scales, List<GradingSystem.DivisionSpec> divisions) {
    }

    /** code, name, default weight, main examination */
    public record TypeDefinition(String code, String name, BigDecimal defaultWeight, boolean mainExamination) {
    }

    public static final List<TypeDefinition> ASSESSMENT_TYPES = List.of(
            new TypeDefinition("ASSIGNMENT", "Assignment", d("10"), false),
            new TypeDefinition("TEST", "Test", d("20"), false),
            new TypeDefinition("MIDTERM", "Midterm examination", d("20"), true),
            new TypeDefinition("TERMINAL", "Terminal examination", d("50"), true),
            new TypeDefinition("ANNUAL", "Annual examination", d("50"), true),
            new TypeDefinition("MOCK", "Mock examination", d("50"), true));

    /** Weight of each assessment type per education level code; pre-primary competency counts every assessment equally. */
    public static final Map<String, Map<String, BigDecimal>> WEIGHTS = Map.of(
            "PRE_PRIMARY", Map.of("ASSIGNMENT", d("25"), "TEST", d("25"), "MIDTERM", d("25"), "TERMINAL", d("25"),
                    "ANNUAL", d("25"), "MOCK", d("25")),
            "PRIMARY", Map.of("ASSIGNMENT", d("10"), "TEST", d("20"), "MIDTERM", d("20"), "TERMINAL", d("50"),
                    "ANNUAL", d("50"), "MOCK", d("50")),
            "O_LEVEL", Map.of("ASSIGNMENT", d("10"), "TEST", d("20"), "MIDTERM", d("20"), "TERMINAL", d("50"),
                    "ANNUAL", d("50"), "MOCK", d("50")),
            "A_LEVEL", Map.of("ASSIGNMENT", d("10"), "TEST", d("20"), "MIDTERM", d("20"), "TERMINAL", d("50"),
                    "ANNUAL", d("50"), "MOCK", d("50")));

    public static final List<SystemDefinition> SYSTEMS = List.of(
            new SystemDefinition("PRE_PRIMARY", "Pre-primary competency", GradingType.COMPETENCY, null, false,
                    List.of(competency("EXCELLENT", "4", "Excellent"),
                            competency("GOOD", "3", "Good"),
                            competency("DEVELOPING", "2", "Developing"),
                            competency("NEEDS_IMPROVEMENT", "1", "Needs improvement")),
                    List.of()),
            new SystemDefinition("PRIMARY", "Primary (PSLE style)", GradingType.PERCENTAGE, null, true,
                    List.of(band("81", "100", "A", null, "Excellent"),
                            band("61", "80.99", "B", null, "Very good"),
                            band("41", "60.99", "C", null, "Good"),
                            band("21", "40.99", "D", null, "Satisfactory"),
                            band("0", "20.99", "E", null, "Fail")),
                    List.of()),
            new SystemDefinition("O_LEVEL", "O-Level (CSEE style)", GradingType.PERCENTAGE, 7, true,
                    List.of(band("75", "100", "A", "1", "Excellent"),
                            band("65", "74.99", "B", "2", "Very good"),
                            band("45", "64.99", "C", "3", "Good"),
                            band("30", "44.99", "D", "4", "Satisfactory"),
                            band("0", "29.99", "F", "5", "Fail")),
                    List.of(division("I", "7", "17"), division("II", "18", "21"), division("III", "22", "25"),
                            division("IV", "26", "33"), division("0", "34", "35"))),
            new SystemDefinition("A_LEVEL", "A-Level (ACSEE style)", GradingType.PERCENTAGE, 3, true,
                    List.of(band("80", "100", "A", "1", "Excellent"),
                            band("70", "79.99", "B", "2", "Very good"),
                            band("60", "69.99", "C", "3", "Good"),
                            band("50", "59.99", "D", "4", "Average"),
                            band("40", "49.99", "E", "5", "Satisfactory"),
                            band("35", "39.99", "S", "6", "Subsidiary"),
                            band("0", "34.99", "F", "7", "Fail")),
                    List.of(division("I", "3", "9"), division("II", "10", "12"), division("III", "13", "17"),
                            division("IV", "18", "19"), division("0", "20", "21"))));

    private static GradingSystem.ScaleSpec band(String min, String max, String grade, String points, String remarks) {
        return new GradingSystem.ScaleSpec(d(min), d(max), grade, points == null ? null : d(points), remarks);
    }

    private static GradingSystem.ScaleSpec competency(String grade, String points, String remarks) {
        return new GradingSystem.ScaleSpec(null, null, grade, d(points), remarks);
    }

    private static GradingSystem.DivisionSpec division(String name, String min, String max) {
        return new GradingSystem.DivisionSpec(name, d(min), d(max));
    }

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }
}
