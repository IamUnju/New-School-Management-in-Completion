package com.schoolmanagement.core.application.dto.response;

import java.util.UUID;

public record ClassResponse(UUID id, String name, UUID academicYearId, String academicYearName, UUID gradeLevelId,
                            String gradeLevelName, int gradeSequence, UUID streamId, String streamName,
                            Integer capacity, UUID classTeacherId, String classTeacherName, String status) {
}
