package com.schoolmanagement.academics.application.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public record TeacherAssignmentResponse(UUID id, UUID employeeId, String teacherName, UUID classSubjectId, UUID classId,
                                        String className, UUID subjectId, String subjectName, int periodsPerWeek,
                                        UUID termId, LocalDate assignedDate, String status) {
}
