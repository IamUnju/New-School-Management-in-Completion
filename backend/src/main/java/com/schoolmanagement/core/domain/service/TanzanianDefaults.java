package com.schoolmanagement.core.domain.service;

import java.util.List;
import java.util.Map;

/**
 * The Tanzanian education structure from Baby Class to Form 6, used when a school is registered.
 * Grade sequence numbers run across all levels (1..15) so promotion follows Standard 7 → Form 1.
 * Schools choose which levels they offer; sequence numbers stay the same either way.
 */
public final class TanzanianDefaults {

    public static final String PRE_PRIMARY = "PRE_PRIMARY";
    public static final String PRIMARY = "PRIMARY";
    public static final String O_LEVEL = "O_LEVEL";
    public static final String A_LEVEL = "A_LEVEL";

    public record GradeDefinition(String name, String code, int sequence) {
    }

    public record LevelDefinition(String code, String name, int sequence, List<GradeDefinition> grades) {
    }

    public static final List<LevelDefinition> LEVELS = List.of(
            new LevelDefinition(PRE_PRIMARY, "Pre-primary", 1, List.of(
                    new GradeDefinition("Baby Class", "BABY", 1),
                    new GradeDefinition("Middle Class", "MIDDLE", 2))),
            new LevelDefinition(PRIMARY, "Primary", 2, List.of(
                    new GradeDefinition("Standard 1", "STD1", 3),
                    new GradeDefinition("Standard 2", "STD2", 4),
                    new GradeDefinition("Standard 3", "STD3", 5),
                    new GradeDefinition("Standard 4", "STD4", 6),
                    new GradeDefinition("Standard 5", "STD5", 7),
                    new GradeDefinition("Standard 6", "STD6", 8),
                    new GradeDefinition("Standard 7", "STD7", 9))),
            new LevelDefinition(O_LEVEL, "Ordinary Secondary (O-Level)", 3, List.of(
                    new GradeDefinition("Form 1", "F1", 10),
                    new GradeDefinition("Form 2", "F2", 11),
                    new GradeDefinition("Form 3", "F3", 12),
                    new GradeDefinition("Form 4", "F4", 13))),
            new LevelDefinition(A_LEVEL, "Advanced Secondary (A-Level)", 4, List.of(
                    new GradeDefinition("Form 5", "F5", 14),
                    new GradeDefinition("Form 6", "F6", 15))));

    /** Settings every school starts with (key → [value, data type]). */
    public static final Map<String, String[]> SETTINGS = Map.of(
            "school.timezone", new String[]{"Africa/Dar_es_Salaam", "STRING"},
            "school.default_language", new String[]{"sw", "STRING"},
            "school.week_start", new String[]{"MONDAY", "STRING"},
            "attendance.mode", new String[]{"DAILY", "STRING"},
            "notifications.sms_enabled", new String[]{"true", "BOOLEAN"});

    private TanzanianDefaults() {
    }

    public static List<LevelDefinition> select(java.util.Collection<String> levelCodes) {
        return LEVELS.stream().filter(level -> levelCodes.contains(level.code())).toList();
    }
}
