package com.schoolmanagement.examinations.domain.service;

import java.time.LocalDate;
import java.util.Locale;

/**
 * Examination number: {SCHOOL_CODE}-{YEAR}-T{TERM}-{GRADE_CODE}-{4-digit sequence}, e.g. NSS-2027-T1-F2-0045.
 * The sequence runs per examination and grade level.
 */
public final class ExaminationNumberFormat {

    private ExaminationNumberFormat() {
    }

    public static String format(String schoolCode, String yearName, LocalDate yearStart, int termNumber, String gradeCode,
                                long sequence) {
        return schoolCode.toUpperCase(Locale.ROOT) + "-" + year(yearName, yearStart) + "-T" + termNumber + "-"
                + gradeCode.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "") + "-" + String.format("%04d", sequence);
    }

    /** "2027" stays "2027"; "2026/2027" becomes "2027"; otherwise the start date's year. */
    static String year(String yearName, LocalDate yearStart) {
        if (yearName != null) {
            var matcher = java.util.regex.Pattern.compile("(\\d{4})(?!.*\\d{4})").matcher(yearName);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return Integer.toString(yearStart.getYear());
    }

    /** Sequence scope in core.number_sequences: one counter per examination and grade level. */
    public static String scope(java.util.UUID examinationId, String gradeCode) {
        return examinationId + ":" + gradeCode.toUpperCase(Locale.ROOT);
    }
}
