package com.schoolmanagement.academics.application.dto.response;

import java.util.UUID;

public record ClassSubjectResponse(UUID id, UUID classId, String className, UUID academicYearId, UUID subjectId,
                                   String subjectCode, String subjectName, String subjectCategory, int periodsPerWeek,
                                   int doublePeriods, String requiresRoomType, boolean active, boolean compulsory,
                                   UUID teacherId, String teacherName, long electiveStudents) {
}
