package com.schoolmanagement.timetable.application.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record VersionResponse(UUID id, UUID academicYearId, UUID termId, String name, String status,
                              OffsetDateTime generatedAt, OffsetDateTime publishedAt, String solverScore,
                              int unassignedLessons, long entries) {
}
