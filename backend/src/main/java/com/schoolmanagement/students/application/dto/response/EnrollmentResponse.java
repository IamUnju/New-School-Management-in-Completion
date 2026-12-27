package com.schoolmanagement.students.application.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public record EnrollmentResponse(UUID id, UUID academicYearId, String academicYearName, UUID classId, String className,
                                 UUID combinationId, boolean boarder, LocalDate enrollmentDate, String status) {
}
