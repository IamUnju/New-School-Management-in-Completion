package com.schoolmanagement.students.application.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Attendance history of one student for a date range, with totals and attendance rate. */
public record StudentAttendanceResponse(LocalDate from, LocalDate to, int present, int absent, int late, int excused,
                                        Double attendanceRate, List<Day> days) {

    public record Day(LocalDate date, String status, String remarks, UUID classId, String className) {
    }
}
