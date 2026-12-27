package com.schoolmanagement.timetable.application.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record ExceptionResponse(UUID id, UUID entryId, LocalDate date, String reason, UUID teacherId, String teacherName,
                                UUID replacementTeacherId, String replacementTeacherName, String className,
                                String subjectName, String periodName, LocalTime startTime, LocalTime endTime) {
}
