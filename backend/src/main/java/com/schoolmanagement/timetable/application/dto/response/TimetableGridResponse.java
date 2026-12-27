package com.schoolmanagement.timetable.application.dto.response;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** A weekly grid for one class, teacher or room: rows are periods, columns are days. */
public record TimetableGridResponse(UUID versionId, String versionName, String versionStatus, String view, UUID targetId,
                                    String title, List<Integer> days, List<Row> rows, List<Cell> cells) {

    public record Row(UUID periodId, String name, LocalTime startTime, LocalTime endTime, boolean breakPeriod) {
    }

    public record Cell(UUID entryId, int dayOfWeek, UUID periodId, UUID classId, String className, UUID subjectId,
                       String subjectCode, String subjectName, UUID teacherId, String teacherName, UUID classroomId,
                       String roomName) {
    }
}
