package com.schoolmanagement.students.application.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public record TransferResponse(UUID id, UUID fromClassId, String fromClassName, UUID toClassId, String toClassName,
                               LocalDate transferDate, String reason, boolean leftSchool) {
}
