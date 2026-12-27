package com.schoolmanagement.timetable.application.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Progress of a background timetable generation. {@code status}: SOLVING, SAVING, COMPLETED, FAILED.
 * {@code warnings} lists what could not be scheduled before solving (e.g. class subjects without a teacher).
 */
public record GenerationJobResponse(UUID jobId, String status, String name, UUID academicYearId, UUID termId,
                                    Instant startedAt, long elapsedSeconds, int timeLimitSeconds, int progressPercent,
                                    String bestScore, int lessons, Integer unassignedLessons, UUID versionId,
                                    String message, List<String> warnings) {
}
