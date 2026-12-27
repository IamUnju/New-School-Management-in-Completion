package com.schoolmanagement.students.application.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A class register for one day: every actively enrolled student and their mark (null when not marked). */
public record AttendanceRegisterResponse(UUID classId, String className, LocalDate date, boolean taken, boolean canTake,
                                         Counts counts, List<Entry> entries) {

    public record Entry(UUID studentId, String admissionNumber, String fullName, String gender, String status,
                        String remarks) {
    }

    public record Counts(int total, int present, int absent, int late, int excused, int unmarked) {
    }
}
