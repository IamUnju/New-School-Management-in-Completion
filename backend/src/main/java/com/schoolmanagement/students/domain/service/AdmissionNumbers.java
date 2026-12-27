package com.schoolmanagement.students.domain.service;

import java.util.Locale;

/** Admission number format: {SCHOOL_CODE}/{YEAR}/{4-digit sequence}, e.g. KIBO/2027/0042. */
public final class AdmissionNumbers {

    private AdmissionNumbers() {
    }

    public static String prefix(String schoolCode, int year) {
        return schoolCode.toUpperCase(Locale.ROOT) + "/" + year + "/";
    }

    public static String scope(int year) {
        return Integer.toString(year);
    }
}
